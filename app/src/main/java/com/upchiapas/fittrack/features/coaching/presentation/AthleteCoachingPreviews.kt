package com.upchiapas.fittrack.features.coaching.presentation
import androidx.compose.runtime.Composable
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant

private val member=PublicMember("trainer","Elena García","elena")
private val athlete=PublicMember("athlete","Ana","ana")
private val request=CoachingRequest("request",athlete,member,RequestStatus.PENDING,Instant.EPOCH,null)
private val ready=AthleteCoachingState(loading=false,confirmed=true,catalogConfirmed=true)
@Preview @Composable fun AthleteWithoutTrainerPreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready,"Mi entrenador") } } }
@Preview @Composable fun AthleteCatalogPreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready.copy(catalog=listOf(member)),"Catálogo de entrenadores") } } }
@Preview @Composable fun AthleteNoResultsPreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready.copy(query="sin coincidencias"),"Catálogo de entrenadores") } } }
@Preview @Composable fun AthleteProfilePreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready.copy(profile=member),"Perfil del entrenador") } } }
@Preview @Composable fun AthletePendingPreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready.copy(requests=listOf(request)),"Estado de solicitud") } } }
@Preview @Composable fun AthleteRejectedPreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready.copy(requests=listOf(request.copy(status=RequestStatus.REJECTED))),"Estado de solicitud") } } }
@Preview @Composable fun AthleteActivePreview() { FitTrackTheme { Surface { AthleteCoachingScreen(ready.copy(relationship=CoachingRelationship("relationship",athlete,member,Instant.EPOCH,null,null,null)),"Mi entrenador") } } }
@Preview @Composable fun AthleteErrorPreview() { FitTrackTheme { Surface { AthleteCoachingScreen(AthleteCoachingState(loading=false,message="No hay conexión. Pulsa Actualizar."),"Mi entrenador") } } }
