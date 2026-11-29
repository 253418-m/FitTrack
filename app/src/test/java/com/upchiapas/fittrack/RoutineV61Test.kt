package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.routines.data.RoutineDto
import com.upchiapas.fittrack.features.routines.domain.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class RoutineV61Test {
 @Test fun onlyApprovedDifficultyLabelsAreValid() {
  val exercises=listOf(ExerciseInput("Sentadilla",1,1,0))
  for(d in RoutineDifficulty.entries)validateRoutine("Pierna","Pierna",d.label,20,exercises)
  for(s in listOf("","Inicial","intermedio"," Intermedio ")) {
   assertThrows(RoutineFailure::class.java){validateRoutine("Pierna","Pierna",s,20,exercises)}
  }
 }
 @Test fun cancelledResponseRetainsHistoryAndReason() {
  val id="00000000-0000-4000-8000-000000000001"
  val member="""{"id":"$id","name":"Ejemplo","username":"ejemplo"}"""
  val dto=Json.decodeFromString<RoutineDto>("""{"id":"$id","relationship_id":"$id","athlete":$member,"trainer":$member,"scheduled_date":"2026-11-28","name":"Pierna","muscle_group":"Pierna","level":"Principiante","duration_minutes":20,"status":"CANCELLED","completed_at":null,"created_at":"2026-11-28T07:00:00Z","updated_at":"2026-11-28T08:00:00Z","revision":2,"exercises":[{"id":"$id","name":"Sentadilla","sets":1,"repetitions":1,"position":0}],"cancelled_at":"2026-11-28T08:00:00Z","cancellation_reason":"RELATIONSHIP_ENDED"}""")
  val r=dto.domain()
  assertEquals(RoutineStatus.CANCELLED,r.status)
  assertEquals(Instant.parse("2026-11-28T08:00:00Z"),r.cancelledAt)
  assertEquals("RELATIONSHIP_ENDED",r.cancellationReason)
  assertEquals(2,r.revision);assertEquals(1,r.exercises.size)
 }
}
