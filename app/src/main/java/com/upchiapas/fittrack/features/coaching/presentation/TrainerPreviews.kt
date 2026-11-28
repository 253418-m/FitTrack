package com.upchiapas.fittrack.features.coaching.presentation
import androidx.compose.runtime.Composable
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
private val a=PublicMember("00000000-0000-4000-8000-000000000001","Ana Ejemplo","ana_ejemplo")
private val t=PublicMember("00000000-0000-4000-8000-000000000002","Luis Ejemplo","coach_ejemplo")
private val relation=CoachingRelationship("00000000-0000-4000-8000-000000000003",a,t,Instant.parse("2026-11-28T07:00:00Z"),null,null,null)
@Composable private fun Frame(state: TrainerState,title: String) { FitTrackTheme { Surface { TrainerScreen(state,title,{},{},{},{_,_->},{}) } } }
@Preview @Composable fun AthletesEmptyPreview() = Frame(TrainerState(loading=false),"Mis atletas")
@Preview @Composable fun AthletesContentPreview() = Frame(TrainerState(loading=false,athletes=listOf(relation)),"Mis atletas")
@Preview @Composable fun PendingRequestsPreview() = Frame(TrainerState(loading=false,requests=listOf(CoachingRequest("00000000-0000-4000-8000-000000000004",a,t,RequestStatus.PENDING,relation.startedAt,null))),"Solicitudes recibidas")
@Preview @Composable fun ResolvedRequestsPreview() = Frame(TrainerState(loading=false,requests=listOf(CoachingRequest("00000000-0000-4000-8000-000000000004",a,t,RequestStatus.ACCEPTED,relation.startedAt,relation.startedAt))),"Solicitudes recibidas")
@Preview @Composable fun AthleteDetailPreview() = Frame(TrainerState(loading=false,detail=relation),"Detalle del atleta")
@Preview @Composable fun NetworkErrorPreview() = Frame(TrainerState(loading=false,loadFailed=true,message=coachingMessage("OFFLINE")),"Mis atletas")
@Preview @Composable fun TrainerIdentityPreview() { FitTrackTheme { Surface { TrainerIdentity(User(t.id,t.name,t.username,"example@example.com",Role.TRAINER),{}) } } }

@Preview @Composable fun AthleteInitialDetailPreview() = Frame(TrainerState(loading=false),"Detalle del atleta")
@Preview @Composable fun AthleteUnavailableDetailPreview() = Frame(TrainerState(loading=false,detailPhase=DetailPhase.Unavailable),"Detalle del atleta")
