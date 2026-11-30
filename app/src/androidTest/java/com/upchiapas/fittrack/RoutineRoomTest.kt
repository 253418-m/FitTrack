package com.upchiapas.fittrack

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.upchiapas.fittrack.core.database.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class RoutineRoomTest {
 private val context=ApplicationProvider.getApplicationContext<android.content.Context>()
 private lateinit var db:RoutineDatabase
 private val name="qa-routine-room.db"
 @Before fun open(){context.deleteDatabase(name);db=Room.databaseBuilder(context,RoutineDatabase::class.java,name).build()}
 @After fun close(){db.close();context.deleteDatabase(name)}
 private fun metadata(owner:String="a")=RoutineSyncEntity(owner,"link","trainer",42,"{}")
 private fun row(owner:String="a")=CachedRoutineEntity(owner,"r","link","trainer","2026-11-29",1,"PENDING",42,"{}")
 private fun exercise(owner:String="a",id:String="e")=CachedExerciseEntity(owner,"r",id,"Sentadillas",3,12,0)
 @Test fun persistsAfterCloseAndReopen()=runBlocking{
  db.routines().replace(metadata(),listOf(row()),listOf(exercise()))
  db.close();db=Room.databaseBuilder(context,RoutineDatabase::class.java,name).build()
  assertEquals("Sentadillas",db.routines().exercises("a","r").single().name)
  assertEquals(42L,db.routines().metadata("a")!!.syncedAt)
 }
 @Test fun replacementRemovesObsoleteExercises()=runBlocking{
  db.routines().replace(metadata(),listOf(row()),listOf(exercise()))
  db.routines().replace(metadata(),listOf(row().copy(revision=2)),listOf(exercise(id="new")))
  assertEquals("new",db.routines().exercises("a","r").single().id)
  assertEquals(2,db.routines().routines("a").single().revision)
 }
 @Test fun emptySnapshotIsDifferentFromNeverSynchronized()=runBlocking{
  assertNull(db.routines().metadata("a"))
  db.routines().replace(metadata(),emptyList(),emptyList())
  assertNotNull(db.routines().metadata("a"));assertTrue(db.routines().routines("a").isEmpty())
 }
 @Test fun isolatedOwnersEvenWithSameRoutineId()=runBlocking{
  for(owner in listOf("a","b"))db.routines().replace(metadata(owner),listOf(row(owner)),listOf(exercise(owner)))
  db.routines().clear("a")
  assertNull(db.routines().metadata("a"));assertTrue(db.routines().exercises("a","r").isEmpty())
  assertEquals(1,db.routines().routines("b").size);assertEquals(1,db.routines().exercises("b","r").size)
 }
 @Test fun cascadeOnRoutineRevocation()=runBlocking{
  db.routines().replace(metadata(),listOf(row()),listOf(exercise()))
  db.routines().deleteRoutine("a","r")
  assertTrue(db.routines().exercises("a","r").isEmpty())
 }
 @Test fun transactionRollsBackOnDuplicatePosition()=runBlocking{
  db.routines().replace(metadata(),listOf(row()),listOf(exercise()))
  try{db.routines().replace(metadata(),listOf(row().copy(revision=2)),listOf(exercise(),exercise(id="duplicate")));fail("Expected constraint")}catch(_:android.database.sqlite.SQLiteConstraintException){}
  assertEquals(1,db.routines().routines("a").single().revision)
  assertEquals("e",db.routines().exercises("a","r").single().id)
 }
 @Test fun foreignKeyRejectsOrphan()=runBlocking{
  try{db.routines().insertExercises(listOf(exercise()));fail("Expected FK constraint")}catch(_:android.database.sqlite.SQLiteConstraintException){}
 }
 @Test fun logoutClearsEveryPrivateTable()=runBlocking{
  db.routines().replace(metadata(),listOf(row()),listOf(exercise()))
  db.routines().clearAll()
  assertNull(db.routines().metadata("a"));assertTrue(db.routines().routines("a").isEmpty());assertTrue(db.routines().exercises("a","r").isEmpty())
 }
}
