package com.upchiapas.fittrack.features.habits.domain

import java.time.LocalDate
import java.time.Instant

data class HabitDraft(val water:Boolean=false,val sleep:Boolean=false,val stretching:Boolean=false)
data class HabitDay(val exists:Boolean,val id:String?,val date:LocalDate,val draft:HabitDraft,val steps:Int,
 val stepsCompleted:Boolean,val revision:Int?,val resetGeneration:Int,val createdAt:Instant?,val updatedAt:Instant?,
 val completedCount:Int,val goalReached:Boolean,val progressPercent:Int)
enum class HabitWeekState { PAST_REACHED, PAST_NOT_REACHED, TODAY_PENDING, TODAY_REACHED, FUTURE }
data class HabitWeekDay(val date:LocalDate,val state:HabitWeekState,val record:HabitDay)
data class HabitSummary(val businessDate:LocalDate,val timeZone:String,val today:HabitDay,val completedCount:Int,
 val goalReached:Boolean,val progressPercent:Int,val goalCount:Int,val totalHabits:Int,
 val currentStreak:Int,val bestStreak:Int,val week:List<HabitWeekDay>,val history:List<HabitDay>)
fun Exception.isTemporaryHabitReadFailure() = (this as? HabitFailure)?.code in setOf("OFFLINE", "TIMEOUT", "SERVICE_UNAVAILABLE")

class HabitFailure(val code:String,val ambiguous:Boolean=false,val operation:HabitMutationKey?=null):Exception(code)
interface HabitRepository {
 suspend fun daily(date:LocalDate):HabitDay
 fun cachedSummary():HabitSummary? = null
 suspend fun summary():HabitSummary
 suspend fun save(day:HabitDay,draft:HabitDraft):HabitDay
 suspend fun saveQueued(day:HabitDay,draft:HabitDraft,owner:String,generation:Long):HabitDay = save(day,draft)
 suspend fun reset(day:HabitDay)
 suspend fun steps(day:HabitDay,total:Int):HabitDay
}
class GetHabitDay(private val r:HabitRepository){suspend operator fun invoke(date:LocalDate)=r.daily(date)}
class GetHabitSummary(private val r:HabitRepository){
 suspend operator fun invoke()=r.summary()
 fun cached()=r.cachedSummary()
}
class SaveHabits(private val r:HabitRepository){suspend operator fun invoke(day:HabitDay,draft:HabitDraft)=r.save(day,draft)}
class ResetHabits(private val r:HabitRepository){suspend operator fun invoke(day:HabitDay){if(!day.exists)throw HabitFailure("VALIDATION_ERROR");r.reset(day)}}
class SyncHabitSteps(private val r:HabitRepository){suspend operator fun invoke(day:HabitDay,total:Int):HabitDay{if(total<0)throw HabitFailure("VALIDATION_ERROR");return r.steps(day,total)}}
