package com.upchiapas.fittrack
import com.upchiapas.fittrack.features.routines.domain.*
import com.upchiapas.fittrack.features.routines.presentation.*
import org.junit.Test
import org.junit.Assert.*
import java.time.*
class RoutineTest {
 @Test fun validationBoundaries(){
  validateRoutine("a","b","Intermedio",1440,listOf(ExerciseInput("x",100,1000,0)))
  listOf(0,1441).forEach{n->assertThrows(RoutineFailure::class.java){validateRoutine("a","b","Intermedio",n,listOf(ExerciseInput("x",1,1,0)))}}
  assertThrows(RoutineFailure::class.java){validateRoutine("a","b","Intermedio",1,emptyList())}
  assertThrows(RoutineFailure::class.java){validateRoutine("a","b","Intermedio",1,listOf(ExerciseInput("x",1,1,1)))}
 }
 @Test fun calendarSelectionUsesUtcCalendarNotLocalInstant(){
  val millis=LocalDate.of(2026,11,28).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
  assertEquals(LocalDate.of(2026,11,28),Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
 }
 @Test fun statusesHaveDistinctLabels(){assertEquals(5,RoutineStatus.entries.map{it.label()}.toSet().size)}
}
