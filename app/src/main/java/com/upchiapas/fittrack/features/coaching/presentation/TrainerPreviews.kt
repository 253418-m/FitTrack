package com.upchiapas.fittrack.features.coaching.presentation
import androidx.compose.runtime.Composable
import androidx.compose.material3.Surface
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.core.designsystem.components.FitTrackAccountHeader
import com.upchiapas.fittrack.core.designsystem.components.FitTrackTopBar
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.features.auth.domain.User
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
private val a=PublicMember("athlete","Ana Ejemplo","ana_ejemplo")
private val t=PublicMember("trainer","Luis Ejemplo","coach_ejemplo")
private val relation=CoachingRelationship("relationship",a,t,Instant.EPOCH,null,null,null)
private val ready=TrainerState(athletes=CoachingResource(LoadPhase.Content,emptyList()),capacity=CoachingResource(LoadPhase.Content,TrainerCapacity(10,0,10)))
@Composable private fun Frame(state:TrainerState,title:String){
 FitTrackTheme{
  Surface{
   val detail=title=="Detalle del atleta"
   TrainerScreen(state,title,expectedAthleteId=if(detail)a.id else null,header={
    if(detail)FitTrackTopBar(title,onBack={}) else FitTrackAccountHeader(t.name,"Entrenador",{})
   })
  }
 }
}
@Preview @Composable fun AthletesEmptyPreview()=Frame(ready,"Mis atletas")
@Preview @Composable fun AthletesContentPreview()=Frame(ready.copy(athletes=CoachingResource(LoadPhase.Content,listOf(relation)),capacity=CoachingResource(LoadPhase.Content,TrainerCapacity(10,1,9))),"Mis atletas")
@Preview @Composable fun TrainerReviewsEmptyPreview()=Frame(ready.copy(reviews=ReviewFeed(LoadPhase.Content)),"Mis opiniones")
@Preview @Composable fun TrainerReviewsContentPreview()=Frame(ready.copy(reviews=ReviewFeed(LoadPhase.Content,listOf(TrainerReview("review",a,t.id,4,"Buen seguimiento",Instant.EPOCH,Instant.EPOCH)),1,1)),"Mis opiniones")
@Preview @Composable fun AthleteDetailPreview()=Frame(ready.copy(detail=relation,detailAthleteId=a.id,detailPhase=DetailPhase.Content),"Detalle del atleta")
@Preview @Composable fun NetworkErrorPreview()=Frame(ready.copy(athletes=CoachingResource(LoadPhase.Error,error="No hay conexión.")),"Mis atletas")
@Preview @Composable fun AthleteInitialDetailPreview()=Frame(TrainerState(),"Detalle del atleta")
@Preview @Composable fun AthleteUnavailableDetailPreview()=Frame(ready.copy(detailAthleteId=a.id,detailPhase=DetailPhase.Unavailable),"Detalle del atleta")
@Preview @Composable fun TrainerIdentityPreview(){FitTrackTheme{Surface{TrainerIdentity(User(t.id,t.name,t.username,"example@example.com",Role.TRAINER),{})}}}
