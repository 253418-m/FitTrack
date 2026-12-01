package com.upchiapas.fittrack.features.habits.data
import kotlinx.serialization.Serializable
import retrofit2.http.*
import com.upchiapas.fittrack.features.habits.domain.*
import java.time.LocalDate
import java.time.Instant
import java.util.UUID

@Serializable data class HabitWrite(val expected_id:String?,val expected_revision:Int?,val expected_reset_generation:Int,
 val water_completed:Boolean,val sleep_completed:Boolean,val stretching_completed:Boolean)
@Serializable data class HabitStepsWrite(val expected_id:String?,val expected_revision:Int?,val expected_reset_generation:Int,val steps:Int)
@Serializable data class HabitDayDto(val exists:Boolean,val id:String?,val habit_date:String,
 val water_completed:Boolean,val sleep_completed:Boolean,val stretching_completed:Boolean,val steps:Int,val steps_completed:Boolean,
 val revision:Int?,val reset_generation:Int,val created_at:String?,val updated_at:String?,val completed_count:Int,
 val goal_reached:Boolean,val progress_percent:Int){
 fun domain():HabitDay {
  id?.let(UUID::fromString)
  require(reset_generation>=0 && steps>=0 && completed_count in 0..4 && progress_percent==completed_count*25)
  require(goal_reached==(completed_count>=3) && steps_completed==(steps>=8000))
  require(exists==(id!=null) && exists==(revision!=null) && (revision==null || revision>0))
  require(if(exists)created_at!=null && updated_at!=null else steps==0 && completed_count==0 && created_at==null && updated_at==null)
  require(completed_count==listOf(water_completed,sleep_completed,stretching_completed,steps_completed).count{it})
  return HabitDay(exists,id,LocalDate.parse(habit_date),HabitDraft(water_completed,sleep_completed,stretching_completed),
   steps,steps_completed,revision,reset_generation,created_at?.let(Instant::parse),updated_at?.let(Instant::parse),
   completed_count,goal_reached,progress_percent)
 }
}
@Serializable data class HabitWeekDto(val date:String,val state:String,val record:HabitDayDto){
 fun domain()=HabitWeekDay(LocalDate.parse(date),HabitWeekState.valueOf(state),record.domain())
}
@Serializable data class HabitSummaryDto(val business_date:String,val time_zone:String,val today:HabitDayDto,
 val completed_count:Int,val goal_reached:Boolean,val progress_percent:Int,val goal_count:Int,val total_habits:Int,
 val current_streak:Int,val best_streak:Int,val week:List<HabitWeekDto>,val history:List<HabitDayDto>){
 fun domain():HabitSummary {
  val day=today.domain();val days=week.map{it.domain()};val date=LocalDate.parse(business_date)
  require(time_zone=="America/Merida" && day.date==date && days.size==7 && days.map{it.date}.distinct().size==7)
  require(days.first().date.dayOfWeek.value==1 && days.map{it.date}==(0L..6L).map{days.first().date.plusDays(it)})
  require(completed_count==day.completedCount && goal_reached==day.goalReached && progress_percent==day.progressPercent)
  require(goal_count==3 && total_habits==4 && current_streak>=0 && best_streak>=current_streak)
  return HabitSummary(date,time_zone,day,completed_count,goal_reached,progress_percent,goal_count,total_habits,
   current_streak,best_streak,days,history.map{it.domain()})
 }
}
interface HabitApi {
 @GET("api/v1/habits/daily/{date}") suspend fun daily(@Path("date") date:String):HabitDayDto
 @GET("api/v1/habits/history") suspend fun summary():HabitSummaryDto
 @PUT("api/v1/habits/daily/{date}") suspend fun save(@Path("date") date:String,@Body body:HabitWrite,@Tag lease:com.upchiapas.fittrack.core.network.AuthorizedSession?=null):HabitDayDto
 @PUT("api/v1/habits/daily/{date}/steps") suspend fun steps(@Path("date") date:String,@Body body:HabitStepsWrite,@Tag lease:com.upchiapas.fittrack.core.network.AuthorizedSession?=null):HabitDayDto
 @DELETE("api/v1/habits/daily/{date}") suspend fun reset(@Path("date") date:String,@Query("expected_id") id:String,@Query("expected_revision") revision:Int,@Tag lease:com.upchiapas.fittrack.core.network.AuthorizedSession?=null)
}
