"""Private operator CLI. No administrative HTTP endpoints."""
import argparse
from getpass import GetPassWarning, getpass
import warnings
from os import getlogin

from app.admin import operator as p09_operator
from app.admin.model import SportAuthorization
from app.admin.schemas import PrivateCredentials, ReasonInput
from app.db.session import isolated_url, verify_isolation
from uuid import UUID
from sqlalchemy import create_engine, select
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.orm import Session
from app.core.config import Settings
from app.core.errors import ApiError
from app.invitations.model import GymInvitation
from app.invitations.service import capacity, create_invitation, lock_role, revoke_invitation
from app.users.model import User, utc_now


def main():
    parser = argparse.ArgumentParser(description="FitTrack Gym: operador privado")
    commands = parser.add_subparsers(dest="command", required=True)
    for name in ("capacity", "invite"):
        command = commands.add_parser(name)
        command.add_argument("--role", choices=["ATHLETE", "TRAINER"], required=True)
    commands.add_parser("list")
    commands.add_parser("legacy-users")
    for name in ("revoke", "deactivate"):
        command = commands.add_parser(name)
        command.add_argument("id", type=UUID)
    cmd = commands.add_parser("trainer-capacity")
    cmd.add_argument("id", type=UUID)
    cmd.add_argument("--set", type=int, dest="value")
    commands.add_parser("trainer-capacities")
    cmd = commands.add_parser("end-relationship")
    cmd.add_argument("id", type=UUID)
    cmd.add_argument("--reason", required=True)
    commands.add_parser("provision-admin")
    recover = commands.add_parser("recover-admin")
    recover.add_argument("--reason", required=True)
    regularize = commands.add_parser("regularize-membership")
    regularize.add_argument("id", type=UUID)
    regularize.add_argument("--reason", required=True)
    args = parser.parse_args()
    try:
        settings = Settings()
        url = isolated_url(settings)
        engine = create_engine(url, hide_parameters=True)
    except (ValueError, RuntimeError):
        parser.exit(1, "ISOLATION_REQUIRED: configuración no autorizada para P09.\n")
    result_id = None
    try:
        with engine.connect() as connection:
            verify_isolation(connection, url.database)
        credentials = None
        if args.command in ("provision-admin", "recover-admin"):
            name = input("Nombre: ")
            email = input("Correo: ")
            username = input("Usuario: ")
            with warnings.catch_warnings():
                warnings.simplefilter("error", GetPassWarning)
                password = getpass("Contraseña: ")
                if password != getpass("Confirmar contraseña: "):
                    raise ValueError("Las contraseñas no coinciden")
            credentials = PrivateCredentials(name=name, email=email, username=username, password=password)
            del password
        with Session(engine, expire_on_commit=False) as db, db.begin():
            db.info["p09_membership"] = True
            if args.command == "provision-admin":
                result_id = p09_operator.provision(db, credentials, getlogin())
            elif args.command == "recover-admin":
                result_id = p09_operator.recover(db, credentials, getlogin(), ReasonInput(reason=args.reason).reason)
            elif args.command == "regularize-membership":
                result_id = p09_operator.regularize(db, args.id, getlogin(), ReasonInput(reason=args.reason).reason)
            elif args.command == "trainer-capacity":
                from app.coaching.service import capacity as individual, set_capacity, trainer
                trainer(db, args.id)
                result = individual(db,args.id) if args.value is None else set_capacity(db,args.id,args.value)
                if args.value is not None:
                    db.commit()
                print(result)
            elif args.command == "trainer-capacities":
                from app.coaching.service import profiles
                for profile in profiles(db):
                    print(profile.id,profile.capacity_total,profile.capacity_occupied,profile.capacity_available)
            elif args.command == "end-relationship":
                from app.coaching.service import admin_end
                admin_end(db, args.id, getlogin(), args.reason)
            elif args.command == "capacity":
                lock_role(db, args.role)
                print(capacity(db, args.role, settings))
            elif args.command == "invite":
                item, code = create_invitation(db, args.role, settings)
                # Commit before exposing the only plaintext copy to the authorized terminal.
                db.commit()
                print(f"Invitación {item.id}: {code}")
            elif args.command == "list":
                for item in db.scalars(select(GymInvitation).order_by(GymInvitation.created_at)):
                    state = "CONSUMED" if item.consumed_at else "REVOKED" if item.revoked_at else "EXPIRED" if item.expires_at <= utc_now() else "PENDING"
                    print(item.id, item.role, state, item.created_at, item.expires_at)
            elif args.command == "legacy-users":
                granted = select(SportAuthorization.user_id)
                for user in db.scalars(select(User).where(User.role != "ADMIN", User.id.not_in(granted))):
                    print(user.id, user.role, "active" if user.is_active else "inactive")
            elif args.command == "revoke":
                revoke_invitation(db, args.id)
            elif args.command == "deactivate":
                raise ApiError(410, "USE_ADMIN_DEACTIVATION", "Usa la baja administrativa con motivo en P09.")
        if result_id is not None:
            print(f"Operación confirmada: {result_id}")
    except (ApiError, ValueError, RuntimeError, OSError, GetPassWarning, SQLAlchemyError) as error:
        parser.exit(1, f"{getattr(error, 'code', 'INVALID_OPERATION')}: operación no completada.\n")
    finally:
        engine.dispose()


if __name__ == "__main__":
    main()
