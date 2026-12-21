package com.ustaad.fresh.data
import androidx.room.*
import kotlinx.coroutines.flow.Flow
@Entity(tableName="matches")
data class MatchEntity(@PrimaryKey val id:String,val createdAt:Long,val updatedAt:Long,val finished:Boolean,val shoaibFrames:Int,val naeemFrames:Int,val stateJson:String)
@Dao interface MatchDao {
 @Query("SELECT * FROM matches WHERE finished=0 ORDER BY updatedAt DESC LIMIT 1") fun observeActive():Flow<MatchEntity?>
 @Query("SELECT * FROM matches WHERE finished=1 ORDER BY updatedAt DESC") fun observeHistory():Flow<List<MatchEntity>>
 @Query("SELECT * FROM matches ORDER BY updatedAt DESC") fun observeAll():Flow<List<MatchEntity>>
 @Query("SELECT * FROM matches WHERE id=:id LIMIT 1") suspend fun get(id:String):MatchEntity?
 @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun put(entity:MatchEntity)
 @Delete suspend fun delete(entity:MatchEntity)
 @Query("DELETE FROM matches WHERE id LIKE 'DEMO-2026-%'") suspend fun deleteDemoMatches()
 @Query("SELECT COUNT(*) FROM matches WHERE id LIKE 'DEMO-2026-%'") suspend fun countDemoMatches():Int
}
@Database(entities=[MatchEntity::class],version=1,exportSchema=false)
abstract class UstaadDatabase:RoomDatabase(){
 abstract fun matchDao():MatchDao
 companion object{
  @Volatile private var instance:UstaadDatabase?=null
  fun get(context:android.content.Context):UstaadDatabase=instance?:synchronized(this){instance?:Room.databaseBuilder(context.applicationContext,UstaadDatabase::class.java,"ustaad_fresh.db").build().also{instance=it}}
 }
}
