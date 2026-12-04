"""Expand users and add administrative persistence without enabling new flows."""

from alembic import context, op
import sqlalchemy as sa

revision = "p09b01_admin"
down_revision = "h608push01"
branch_labels = None
depends_on = None


def _create_user_state():
    op.add_column("users", sa.Column("account_status", sa.String(18)))
    op.add_column("users", sa.Column("session_version", sa.Integer(), nullable=False, server_default=sa.text("0")))
    op.add_column("users", sa.Column("folio", sa.String(24)))
    op.execute("UPDATE users SET account_status = CASE WHEN is_active THEN 'ACTIVE' ELSE 'INACTIVE' END")

    for role, prefix, sequence in (
        ("ATHLETE", "MEM-", "p09_athlete_folio_seq"),
        ("TRAINER", "CON-", "p09_trainer_folio_seq"),
    ):
        op.execute(f"CREATE SEQUENCE {sequence} AS bigint NO CYCLE")
        op.execute(f"""
            WITH numbered AS (
                SELECT id, row_number() OVER (ORDER BY created_at, id)::text AS number
                FROM users WHERE role = '{role}'
            )
            UPDATE users AS u
            SET folio = '{prefix}' || lpad(n.number, greatest(4, length(n.number)), '0')
            FROM numbered AS n WHERE n.id = u.id
        """)
        op.execute(f"""
            SELECT setval('{sequence}', greatest(count(*), 1), count(*) > 0)
            FROM users WHERE role = '{role}'
        """)

    op.alter_column("users", "is_active", existing_type=sa.Boolean(), server_default=None)
    op.alter_column("users", "account_status", existing_type=sa.String(18), nullable=False)
    op.alter_column("users", "username", existing_type=sa.String(30), nullable=True)
    op.alter_column("users", "password_hash", existing_type=sa.String(255), nullable=True)
    op.drop_constraint("ck_users_role", "users", type_="check")
    op.create_check_constraint("ck_users_role", "users", "role IN ('ATHLETE', 'TRAINER', 'ADMIN')")
    op.create_check_constraint(
        "ck_users_account_status", "users", "account_status IN ('PENDING_ACTIVATION', 'ACTIVE', 'INACTIVE')"
    )
    op.create_check_constraint("ck_users_status_compat", "users", "is_active = (account_status = 'ACTIVE')")
    op.create_check_constraint("ck_users_session_version", "users", "session_version >= 0")
    op.create_check_constraint(
        "ck_users_credentials", "users",
        "(username IS NULL) = (password_hash IS NULL) "
        "AND (account_status <> 'ACTIVE' OR username IS NOT NULL) "
        "AND (account_status <> 'PENDING_ACTIVATION' OR username IS NULL) "
        "AND (role <> 'ADMIN' OR username IS NOT NULL) "
        "AND (password_hash IS NULL OR length(btrim(password_hash)) > 0)",
    )
    op.create_check_constraint(
        "ck_users_normalized_identity", "users",
        "email = lower(btrim(email)) AND length(email) > 0 "
        "AND (username IS NULL OR username ~ '^[a-z0-9._]{3,30}$')",
    )
    op.create_check_constraint(
        "ck_users_folio", "users",
        "(role = 'ADMIN' AND folio IS NULL) OR "
        "(role = 'ATHLETE' AND folio IS NOT NULL AND folio ~ '^MEM-[0-9]{4,}$') OR "
        "(role = 'TRAINER' AND folio IS NOT NULL AND folio ~ '^CON-[0-9]{4,}$')",
    )
    op.create_unique_constraint("uq_users_folio", "users", ["folio"])
    op.create_unique_constraint("uq_users_id_role", "users", ["id", "role"])
    op.create_index("uq_users_single_admin", "users", ["role"], unique=True, postgresql_where=sa.text("role = 'ADMIN'"))
    op.create_index("ix_users_role_account_status", "users", ["role", "account_status"])
    op.execute("""
        CREATE FUNCTION p09_sync_user_account() RETURNS trigger
        LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
        DECLARE
            folio_number text;
        BEGIN
            IF TG_OP = 'INSERT' THEN
                IF NEW.folio IS NOT NULL THEN
                    RAISE EXCEPTION 'Folio must be assigned by PostgreSQL' USING ERRCODE = '23514';
                END IF;
                IF NEW.role = 'ATHLETE' THEN
                    folio_number := nextval('p09_athlete_folio_seq')::text;
                    NEW.folio := 'MEM-' || lpad(folio_number, greatest(4, length(folio_number)), '0');
                ELSIF NEW.role = 'TRAINER' THEN
                    folio_number := nextval('p09_trainer_folio_seq')::text;
                    NEW.folio := 'CON-' || lpad(folio_number, greatest(4, length(folio_number)), '0');
                END IF;
                IF NEW.account_status IS NULL THEN
                    NEW.account_status := CASE WHEN NEW.is_active IS FALSE THEN 'INACTIVE' ELSE 'ACTIVE' END;
                ELSIF NEW.is_active IS NOT NULL AND NEW.is_active <> (NEW.account_status = 'ACTIVE') THEN
                    RAISE EXCEPTION 'Conflicting account status values' USING ERRCODE = '23514';
                END IF;
            ELSE
                IF NEW.folio IS DISTINCT FROM OLD.folio OR NEW.role IS DISTINCT FROM OLD.role THEN
                    RAISE EXCEPTION 'Folio and role are immutable' USING ERRCODE = '23514';
                END IF;
                IF NEW.account_status IS DISTINCT FROM OLD.account_status THEN
                    IF NEW.is_active IS DISTINCT FROM OLD.is_active
                       AND NEW.is_active <> (NEW.account_status = 'ACTIVE') THEN
                        RAISE EXCEPTION 'Conflicting account status values' USING ERRCODE = '23514';
                    END IF;
                ELSIF NEW.is_active IS DISTINCT FROM OLD.is_active THEN
                    NEW.account_status := CASE WHEN NEW.is_active THEN 'ACTIVE' ELSE 'INACTIVE' END;
                END IF;
            END IF;
            NEW.is_active := (NEW.account_status = 'ACTIVE');
            RETURN NEW;
        END;
        $$
    """)
    op.execute("""
        CREATE TRIGGER trg_p09_sync_user_account BEFORE INSERT OR UPDATE ON users
        FOR EACH ROW EXECUTE FUNCTION p09_sync_user_account()
    """)


def _create_sport_authorizations():
    op.create_table(
        "sport_authorizations",
        sa.Column("user_id", sa.Uuid(), primary_key=True),
        sa.Column("role", sa.String(7), nullable=False),
        sa.Column("origin", sa.String(24), nullable=False),
        sa.Column("authorized_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("invitation_id", sa.Uuid(), sa.ForeignKey("gym_invitations.id", ondelete="RESTRICT")),
        sa.Column("admin_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT")),
        sa.Column("operator_ref", sa.String(200)),
        sa.Column("reason", sa.String(500)),
        sa.ForeignKeyConstraint(
            ["user_id", "role"], ["users.id", "users.role"], ondelete="RESTRICT",
            name="fk_sport_authorizations_user_role",
        ),
        sa.UniqueConstraint("invitation_id", name="uq_sport_authorizations_invitation"),
        sa.CheckConstraint("role IN ('ATHLETE', 'TRAINER')", name="ck_sport_authorizations_role"),
        sa.CheckConstraint(
            "(origin = 'LEGACY_INVITATION' AND invitation_id IS NOT NULL "
            "AND admin_id IS NULL AND operator_ref IS NULL AND reason IS NULL) OR "
            "(origin = 'ADMIN_REGISTRATION' AND invitation_id IS NULL "
            "AND admin_id IS NOT NULL AND operator_ref IS NULL AND reason IS NULL) OR "
            "(origin = 'OPERATOR_REGULARIZATION' AND invitation_id IS NULL "
            "AND admin_id IS NULL AND operator_ref IS NOT NULL AND reason IS NOT NULL "
            "AND length(btrim(operator_ref)) > 0 AND length(btrim(reason)) > 0)",
            name="ck_sport_authorizations_origin",
        ),
    )
    op.execute("""
        INSERT INTO sport_authorizations (user_id, role, origin, authorized_at, invitation_id)
        SELECT DISTINCT ON (u.id) u.id, u.role, 'LEGACY_INVITATION', i.consumed_at, i.id
        FROM users AS u
        JOIN gym_invitations AS i ON i.consumed_by = u.id AND i.role = u.role
        WHERE i.consumed_at IS NOT NULL AND i.revoked_at IS NULL
        ORDER BY u.id, i.consumed_at, i.id
    """)


def _create_activation():
    op.create_table(
        "activation_tokens",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("user_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("purpose", sa.String(18), nullable=False),
        sa.Column("digest", sa.String(64), nullable=False),
        sa.Column("issued_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("expires_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("consumed_at", sa.DateTime(timezone=True)),
        sa.Column("revoked_at", sa.DateTime(timezone=True)),
        sa.UniqueConstraint("digest", name="uq_activation_tokens_digest"),
        sa.CheckConstraint("purpose = 'ACCOUNT_ACTIVATION'", name="ck_activation_tokens_purpose"),
        sa.CheckConstraint("digest ~ '^[0-9a-f]{64}$'", name="ck_activation_tokens_digest"),
        sa.CheckConstraint(
            "expires_at > issued_at "
            "AND (consumed_at IS NULL OR (consumed_at >= issued_at AND consumed_at < expires_at)) "
            "AND (revoked_at IS NULL OR revoked_at >= issued_at) "
            "AND (consumed_at IS NULL OR revoked_at IS NULL)",
            name="ck_activation_tokens_dates",
        ),
    )
    op.create_index("ix_activation_tokens_user_purpose", "activation_tokens", ["user_id", "purpose"])
    op.create_index(
        "uq_activation_tokens_unclosed", "activation_tokens", ["user_id", "purpose"], unique=True,
        postgresql_where=sa.text("consumed_at IS NULL AND revoked_at IS NULL"),
    )
    op.create_table(
        "activation_email_attempts",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("token_id", sa.Uuid(), sa.ForeignKey("activation_tokens.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("status", sa.String(8), nullable=False, server_default="PENDING"),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("provider_ref", sa.String(200)),
        sa.Column("error_code", sa.String(64)),
        sa.UniqueConstraint("token_id", name="uq_activation_email_token"),
        sa.CheckConstraint("status IN ('PENDING', 'ACCEPTED', 'FAILED', 'UNKNOWN')", name="ck_activation_email_status"),
        sa.CheckConstraint("updated_at >= created_at", name="ck_activation_email_dates"),
        sa.CheckConstraint(
            "error_code IS NULL OR (status IN ('FAILED', 'UNKNOWN') AND error_code ~ '^[A-Z][A-Z0-9_]{0,63}$')",
            name="ck_activation_email_error_code",
        ),
    )


def _create_admin_operations():
    op.create_table(
        "admin_operations",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("admin_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT")),
        sa.Column("operator_ref", sa.String(200)),
        sa.Column("action", sa.String(24), nullable=False),
        sa.Column("target_user_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT")),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("reason", sa.String(500)),
        sa.Column("idempotency_key", sa.Uuid()),
        sa.Column("request_fingerprint", sa.String(64)),
        sa.Column("result_code", sa.String(64), nullable=False),
        sa.Column("result_status", sa.String(18)),
        sa.Column("result_attempt_id", sa.Uuid(), sa.ForeignKey("activation_email_attempts.id", ondelete="RESTRICT")),
        sa.UniqueConstraint("admin_id", "action", "idempotency_key", name="uq_admin_operations_idempotency"),
        sa.CheckConstraint(
            "(admin_id IS NOT NULL AND operator_ref IS NULL AND idempotency_key IS NOT NULL "
            "AND request_fingerprint IS NOT NULL AND target_user_id IS NOT NULL "
            "AND action IN ('REGISTER', 'RESEND', 'DEACTIVATE', 'REACTIVATE')) OR "
            "(admin_id IS NULL AND operator_ref IS NOT NULL AND length(btrim(operator_ref)) > 0 "
            "AND idempotency_key IS NULL AND request_fingerprint IS NULL "
            "AND action IN ('PROVISION_ADMIN', 'RECOVER_ADMIN', 'REGULARIZE'))",
            name="ck_admin_operations_actor",
        ),
        sa.CheckConstraint(
            "request_fingerprint IS NULL OR request_fingerprint ~ '^[0-9a-f]{64}$'",
            name="ck_admin_operations_fingerprint",
        ),
        sa.CheckConstraint(
            "(reason IS NULL OR length(btrim(reason)) > 0) AND "
            "(action NOT IN ('DEACTIVATE', 'REACTIVATE', 'RECOVER_ADMIN', 'REGULARIZE') OR reason IS NOT NULL) "
            "AND (action <> 'REGISTER' OR reason IS NULL)",
            name="ck_admin_operations_reason",
        ),
        sa.CheckConstraint(
            "result_code ~ '^[A-Z][A-Z0-9_]{0,63}$' AND "
            "(result_status IS NULL OR "
            "(action IN ('REGISTER', 'RESEND') AND result_status = 'PENDING_ACTIVATION') OR "
            "(action = 'DEACTIVATE' AND result_status = 'INACTIVE') OR "
            "(action = 'REACTIVATE' AND result_status IN ('ACTIVE', 'PENDING_ACTIVATION')) OR "
            "(action IN ('PROVISION_ADMIN', 'RECOVER_ADMIN') AND result_status IN ('ACTIVE', 'INACTIVE')) OR "
            "(action = 'REGULARIZE' AND result_status IN ('ACTIVE', 'INACTIVE', 'PENDING_ACTIVATION'))) "
            "AND (result_attempt_id IS NULL OR action IN ('REGISTER', 'RESEND'))",
            name="ck_admin_operations_receipt",
        ),
    )
    op.create_index("ix_admin_operations_target_created", "admin_operations", ["target_user_id", "created_at"])


def _protect_admin_references():
    op.execute("""
        CREATE FUNCTION p09_check_admin_references() RETURNS trigger
        LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
        BEGIN
            IF TG_TABLE_NAME = 'activation_tokens' THEN
                IF NOT EXISTS (
                    SELECT 1 FROM users WHERE id = NEW.user_id AND role IN ('ATHLETE', 'TRAINER')
                ) THEN
                    RAISE EXCEPTION 'Activation tokens require a sport account' USING ERRCODE = '23514';
                END IF;
            ELSE
                IF NEW.admin_id IS NOT NULL AND NOT EXISTS (
                    SELECT 1 FROM users WHERE id = NEW.admin_id AND role = 'ADMIN'
                ) THEN
                    RAISE EXCEPTION 'Administrative actor must be ADMIN' USING ERRCODE = '23514';
                END IF;
                IF TG_TABLE_NAME = 'sport_authorizations' THEN
                    IF NEW.origin = 'LEGACY_INVITATION' AND NOT EXISTS (
                        SELECT 1 FROM gym_invitations
                        WHERE id = NEW.invitation_id AND role = NEW.role AND consumed_by = NEW.user_id
                              AND consumed_at IS NOT NULL AND revoked_at IS NULL
                    ) THEN
                        RAISE EXCEPTION 'Historical invitation does not authorize this account' USING ERRCODE = '23514';
                    END IF;
                ELSIF NEW.result_attempt_id IS NOT NULL AND NOT EXISTS (
                    SELECT 1 FROM activation_email_attempts AS attempt
                    JOIN activation_tokens AS token ON token.id = attempt.token_id
                    WHERE attempt.id = NEW.result_attempt_id AND token.user_id = NEW.target_user_id
                ) THEN
                    RAISE EXCEPTION 'Mail receipt does not belong to the target account' USING ERRCODE = '23514';
                END IF;
            END IF;
            RETURN NEW;
        END;
        $$
    """)
    for table in ("activation_tokens", "sport_authorizations", "admin_operations"):
        op.execute(f"""
            CREATE TRIGGER trg_p09_check_admin_refs BEFORE INSERT OR UPDATE ON {table}
            FOR EACH ROW EXECUTE FUNCTION p09_check_admin_references()
        """)


def upgrade():
    if context.is_offline_mode():
        raise RuntimeError("P09.B requires an online PostgreSQL preflight")
    # Freeze legacy writes across validation and the backfill, without rewriting their dates.
    op.execute("LOCK TABLE users, gym_invitations IN ACCESS EXCLUSIVE MODE")
    invalid = op.get_bind().scalar(sa.text("""
        SELECT EXISTS (
            SELECT 1 FROM users
            WHERE email <> lower(btrim(email)) OR length(email) = 0
                OR username !~ '^[a-z0-9._]{3,30}$' OR length(btrim(password_hash)) = 0
        )
    """))
    if invalid:
        raise RuntimeError("P09.B preflight: incompatible legacy identity; no rows were converted")
    _create_user_state()
    _create_sport_authorizations()
    _create_activation()
    _create_admin_operations()
    _protect_admin_references()

    divergent = op.get_bind().scalar(sa.text("""
        SELECT EXISTS (
            SELECT 1 FROM users AS u
            WHERE EXISTS (
                SELECT 1 FROM gym_invitations AS i
                WHERE i.consumed_by = u.id AND i.role = u.role
                    AND i.consumed_at IS NOT NULL AND i.revoked_at IS NULL
            ) <> EXISTS (
                SELECT 1 FROM sport_authorizations AS a
                WHERE a.user_id = u.id AND a.role = u.role
            )
        )
    """))
    if divergent:
        raise RuntimeError("P09.B preflight: divergence in historical sport authorization")


def downgrade():
    if context.is_offline_mode():
        raise RuntimeError("P09.B downgrade requires an online PostgreSQL preflight")
    op.execute("""
        LOCK TABLE users, gym_invitations, sport_authorizations, activation_tokens,
                   activation_email_attempts, admin_operations IN ACCESS EXCLUSIVE MODE
    """)
    has_data = op.get_bind().scalar(sa.text("""
        SELECT EXISTS (SELECT 1 FROM users)
            OR EXISTS (SELECT 1 FROM sport_authorizations)
            OR EXISTS (SELECT 1 FROM activation_tokens)
            OR EXISTS (SELECT 1 FROM activation_email_attempts)
            OR EXISTS (SELECT 1 FROM admin_operations)
    """))
    if has_data:
        raise RuntimeError("P09.B downgrade would lose administrative data or assigned folios")
    op.drop_table("admin_operations")
    op.drop_table("activation_email_attempts")
    op.drop_table("activation_tokens")
    op.drop_table("sport_authorizations")
    op.execute("DROP FUNCTION IF EXISTS p09_check_admin_references()")
    op.execute("DROP TRIGGER trg_p09_sync_user_account ON users")
    op.execute("DROP FUNCTION p09_sync_user_account()")
    op.execute("DROP SEQUENCE p09_athlete_folio_seq, p09_trainer_folio_seq")
    op.drop_index("ix_users_role_account_status", table_name="users")
    op.drop_index("uq_users_single_admin", table_name="users")
    for name in ("uq_users_folio", "uq_users_id_role"):
        op.drop_constraint(name, "users", type_="unique")
    for name in (
        "ck_users_folio", "ck_users_normalized_identity", "ck_users_credentials", "ck_users_session_version",
        "ck_users_status_compat", "ck_users_account_status", "ck_users_role",
    ):
        op.drop_constraint(name, "users", type_="check")
    op.create_check_constraint("ck_users_role", "users", "role IN ('ATHLETE', 'TRAINER')")
    op.alter_column("users", "is_active", existing_type=sa.Boolean(), server_default=sa.text("true"))
    op.alter_column("users", "username", existing_type=sa.String(30), nullable=False)
    op.alter_column("users", "password_hash", existing_type=sa.String(255), nullable=False)
    for name in ("folio", "session_version", "account_status"):
        op.drop_column("users", name)
