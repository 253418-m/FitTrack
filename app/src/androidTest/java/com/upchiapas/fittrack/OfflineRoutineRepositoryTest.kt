package com.upchiapas.fittrack

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.upchiapas.fittrack.core.database.*
import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.features.auth.data.*
import com.upchiapas.fittrack.features.coaching.data.*
import com.upchiapas.fittrack.features.routines.data.*
import com.upchiapas.fittrack.features.routines.data.local.*
import com.upchiapas.fittrack.features.routines.domain.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import org.junit.*
import org.junit.Assert.*
import java.lang.reflect.Proxy
import java.io.IOException

class OfflineRoutineRepositoryTest {
 private lateinit var db:RoutineDatabase
 private lateinit var local:RoutineLocalDataSource
 private lateinit var repo:OfflineRoutineRepository
 private val snapshot=SessionSnapshot()
 private val a="00000000-0000-0000-0000-000000000001"
 private val t="00000000-0000-0000-0000-000000000002"
 private val id="00000000-0000-0000-0000-000000000003"
 private val linkId="00000000-0000-0000-0000-000000000004"
 private val instant="2026-11-29T00:00:00Z"
 private var offline=false
 private var denial:Int?=null
 private var loseSession=false
 private var linked=true
 private var exerciseName="Sentadillas"
 private var count=1
 private inline fun <reified T> proxy(crossinline call:(String,Array<out Any?>?)->Any?):T =
  Proxy.newProxyInstance(T::class.java.classLoader,arrayOf(T::class.java)){_,method,args->
   try { call(method.name,args) } catch(e:IOException) {
    @Suppress("UNCHECKED_CAST")
    val continuation=args!!.last() as kotlin.coroutines.Continuation<Any?>
    continuation.resumeWith(Result.failure(e))
    kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
   }
  } as T
 @Before fun setup(){
  db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),RoutineDatabase::class.java).build()
  snapshot.current=TokenSnapshot("synthetic-not-a-jwt",Long.MAX_VALUE,1,a)
  local=RoutineLocalDataSource(db,snapshot,Json)
  val auth=proxy<AuthApi>{_,_->if(offline)throw IOException();UserDto(a,"Ana","ana","qa@example.com","ATHLETE",instant)}
  val coaching=proxy<CoachingApi>{_,_->CurrentDto(if(linked)RelationshipDto(linkId,
   com.upchiapas.fittrack.features.coaching.data.MemberDto(a,"Ana","ana"),
   com.upchiapas.fittrack.features.coaching.data.MemberDto(t,"Luis","luis"),instant,null,null,null)else null)}
  val api=proxy<RoutineApi>{method,args->
   denial?.let{throw retrofit2.HttpException(retrofit2.Response.error<Any>(it,okhttp3.ResponseBody.create(null,"{}")))}
   if(loseSession)snapshot.current=null
   val row=RoutineDto(id,linkId,
    com.upchiapas.fittrack.features.routines.data.MemberDto(a,"Ana","ana"),
    com.upchiapas.fittrack.features.routines.data.MemberDto(t,"Luis","luis"),
    "2026-11-29","Pierna","Pierna","Intermedio",45,"PENDING",null,instant,instant,1,
    listOf(ExerciseDto("00000000-0000-0000-0000-000000000005",exerciseName,3,12,0)))
   if(method=="list"){assertNull(args!![0]);assertNull(args[1]);List(count){row}}else row
  }
  repo=OfflineRoutineRepository(api,coaching,auth,local,snapshot,Json)
 }
 @After fun close(){db.close()}
 @Test fun fullAuthorizedSnapshotAndOfflineDetail()=runBlocking{
  assertEquals(RoutineAccess.Online,repo.refresh(a).access)
  offline=true;assertEquals(RoutineAccess.OfflineCached,repo.refresh(a).access)
  assertEquals("Sentadillas",repo.detail(a,id,true)!!.exercises.single().name)
 }
 @Test fun temporaryServerFailureUsesAuthorizedRoomSnapshot()=runBlocking{
  assertEquals(RoutineAccess.Online,repo.refresh(a).access)
  denial=503
  repeat(2) {
   val snapshot=repo.refresh(a)
   assertEquals(RoutineAccess.OfflineCached,snapshot.access)
  }
  assertEquals("Sentadillas",repo.detail(a,id,true)!!.exercises.single().name)
 }
 @Test fun noCacheDoesNotCreateMetadata()=runBlocking{
  offline=true;assertEquals(RoutineAccess.OfflineNoCache,repo.refresh(a).access);assertNull(db.routines().metadata(a))
 }
 @Test fun confirmedEmptySnapshotRetainedOffline()=runBlocking{
  count=0;repo.refresh(a);offline=true
  assertEquals(RoutineAccess.OfflineCachedEmpty,repo.refresh(a).access)
 }
 @Test fun refreshReplacesExercises()=runBlocking{
  repo.refresh(a);exerciseName="Zancadas";repo.refresh(a)
  assertEquals("Zancadas",db.routines().exercises(a,id).single().name)
 }
 @Test fun noTrainerWithoutSnapshotIsConfirmedAbsence()=runBlocking{
  linked=false;val result=repo.refresh(a)
  assertEquals(RoutineAccess.Online,result.access);assertNull(result.relationship);assertNull(db.routines().metadata(a))
 }
 @Test fun revocationClearsRowsAndMetadata()=runBlocking{
  repo.refresh(a);linked=false
  assertEquals(RoutineAccess.Revoked,repo.refresh(a).access);assertNull(db.routines().metadata(a));assertTrue(db.routines().exercises(a,id).isEmpty())
 }
 @Test fun forbiddenIsNotNetworkFallback()=runBlocking{
  repo.refresh(a);denial=403
  try{repo.refresh(a);fail("Expected forbidden")}catch(e:RoutineFailure){assertEquals("FORBIDDEN",e.code)}
  assertNull(db.routines().metadata(a))
 }
 @Test fun expiredSessionCannotReadCache()=runBlocking{
  repo.refresh(a);snapshot.current=snapshot.current!!.copy(expiresAt=0);offline=true
  try{repo.refresh(a);fail("Expected expiry")}catch(e:RoutineFailure){assertEquals("UNAUTHENTICATED",e.code)}
 }
 @Test fun logoutDuringDownloadCannotPersist()=runBlocking{
  loseSession=true
  try{repo.refresh(a);fail("Expected session invalidation")}catch(_:Exception){}
  assertNull(db.routines().metadata(a))
 }
 @Test fun confirmedCompletionSurvivesOfflineRead()=runBlocking{
  val original=repo.refresh(a).routines.single()
  repo.confirmed(a,original.copy(status=RoutineStatus.COMPLETED,revision=2,completedAt=java.time.Instant.now()))
  offline=true
  assertEquals(RoutineStatus.COMPLETED,repo.refresh(a).routines.single().status)
 }
 @Test fun differentOwnerNeverReadsOtherCache()=runBlocking{
  repo.refresh(a);offline=true
  try { repo.refresh(t);fail("Expected owner mismatch") } catch(e:RoutineFailure){assertEquals("UNAUTHENTICATED",e.code)}
  snapshot.current=snapshot.current!!.copy(ownerId=t)
  assertNull(local.read(a,1))
  assertEquals(RoutineAccess.OfflineNoCache,repo.refresh(t).access)
 }
}
