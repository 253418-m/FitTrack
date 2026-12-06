package com.upchiapas.fittrack.features.coaching.presentation
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.upchiapas.fittrack.core.presentation.AthleteNavigationBar
import com.upchiapas.fittrack.ui.theme.FitTrackColors
import androidx.compose.ui.tooling.preview.Preview
import com.upchiapas.fittrack.features.coaching.domain.*
import com.upchiapas.fittrack.ui.theme.FitTrackTheme
import java.time.Instant
private val trainer=TrainerProfile("trainer","Elena García","elena",TrainerCapacity(10,4,6),null,0)
private val member=PublicMember(trainer.id,trainer.name,trainer.username)
private val athlete=PublicMember("athlete","Ana","ana")
private val ready=AthleteCoachingState(current=CoachingResource(LoadPhase.Content))
@Composable private fun Frame(state:AthleteCoachingState,title:String,showBack:Boolean=true){
 FitTrackTheme{
  Scaffold(bottomBar={if(!showBack)AthleteNavigationBar(3){}}){padding->
   Box(Modifier.padding(padding)){
    Surface(color=FitTrackColors.Background){
     AthleteCoachingScreen(state,title,showBack=showBack,athleteName=athlete.name)
    }
   }
  }
 }
}
@Preview @Composable fun AthleteWithoutTrainerPreview()=Frame(ready,"Mi entrenador",showBack=false)
@Preview @Composable fun AthleteCatalogPreview()=Frame(ready.copy(catalog=CoachingResource(LoadPhase.Content,listOf(trainer))),"Catálogo de entrenadores")
@Preview @Composable fun AthleteNoResultsPreview()=Frame(ready.copy(query="sin coincidencias",catalog=CoachingResource(LoadPhase.Content,emptyList())),"Catálogo de entrenadores")
@Preview @Composable fun AthleteProfilePreview()=Frame(ready.copy(profileId=trainer.id,profile=CoachingResource(LoadPhase.Content,trainer),mine=CoachingResource(LoadPhase.Content,MyReview(null,true)),reviews=ReviewFeed(LoadPhase.Content)),"Perfil del entrenador")
@Preview(widthDp=390,heightDp=930) @Composable fun AthleteReviewPreview()=Frame(
 ready.copy(profileId=trainer.id,profile=CoachingResource(LoadPhase.Content,trainer),
  mine=CoachingResource(LoadPhase.Content,MyReview(null,true)),draft=ReviewDraft(trainer.id,rating=4)),
 "Perfil del entrenador")
@Preview @Composable fun AthleteFullTrainerPreview()=Frame(ready.copy(profileId=trainer.id,profile=CoachingResource(LoadPhase.Content,trainer.copy(capacity=TrainerCapacity(10,10,0)))),"Perfil del entrenador")
@Preview @Composable fun AthleteActivePreview()=Frame(ready.copy(current=CoachingResource(LoadPhase.Content,CoachingRelationship("relationship",athlete,member,Instant.EPOCH,null,null,null))),"Mi entrenador",showBack=false)
@Preview @Composable fun AthleteErrorPreview()=Frame(AthleteCoachingState(current=CoachingResource(LoadPhase.Error,error="No hay conexión.")),"Mi entrenador",showBack=false)
@Preview @Composable fun AthleteUncertainPreview()=Frame(ready.copy(pending=PendingCoachingOperation(CoachingMutationKind.Select,trainer.id),mutation=CoachingMutationPhase.Uncertain,message="Resultado incierto. Actualiza para comprobar el estado."),"Mi entrenador",showBack=false)
