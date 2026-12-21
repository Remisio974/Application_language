package fr.lunora

import android.app.Application
import androidx.room.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.util.concurrent.Executors
import org.json.JSONArray

@Entity(primaryKeys=["section","name"])
data class Record(val section:String,val name:String,val kind:String,val value:String) {
    fun unpack():Any=when(kind) {
        "s"->value
        "b"->value.toBooleanStrict()
        "i"->value.toInt()
        "l"->value.toLong()
        "f"->value.toFloat().also {require(it.isFinite())}
        "set"->JSONArray(value).let { a->List(a.length()){a.getString(it)}.toSet() }
        else->error("Type inconnu")
    }
    companion object {
        fun pack(section:String,name:String,v:Any):Record {
            val kind=when(v) {
                is String->"s"
                is Int->"i"
                is Long->"l"
                is Float->"f"
                is Boolean->"b"
                is Set<*>->"set"
                else->error("Type inconnu")
            }
            return Record(section,name,kind,if(v is Set<*>) JSONArray(v.toList()).toString() else v.toString())
        }
    }
}

@Dao abstract class RecordDao {
    @Query("SELECT * FROM Record") abstract fun read():List<Record>
    @Insert(onConflict=OnConflictStrategy.REPLACE) abstract fun put(items:List<Record>)
    @Query("DELETE FROM Record") abstract fun clear()
    @Transaction open fun replace(items:List<Record>) {
        clear()
        put(items)
        check(read().toSet()==items.toSet())
    }
}
@Database(entities=[Record::class],version=1,exportSchema=false)
abstract class ProgressDb:RoomDatabase() { abstract fun data():RecordDao }

class Storage(val app:Application) {
    private val worker=Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val db=Room.databaseBuilder(app,ProgressDb::class.java,"progress.db").build()
    private val dao=db.data()
    val cache=mutableMapOf<Pair<String,String>,Any>()
    var failure by mutableStateOf(false)
    suspend fun open()=withContext(worker) {
        var rows=dao.read()
        if(rows.isEmpty()) {
            val old=listOf("lunora","learning").associateWith {app.getSharedPreferences(it,0).all}
            rows=migrate(old)
            dao.replace(rows)
        }
        rows.forEach {cache[it.section to it.name]=it.unpack()}
    }
    fun put(items:List<Record>) {
        items.forEach {cache[it.section to it.name]=it.unpack()}
        worker.executor.execute {
            try { dao.put(items) }
            catch(e:Exception) { android.os.Handler(app.mainLooper).post {failure=true} }
        }
    }
    suspend fun replace(items:List<Record>)=withContext(worker) {
        val next=items.associate { (it.section to it.name) to it.unpack() }
        dao.replace(items)
        cache.clear()
        cache.putAll(next)
    }
    fun snapshot()=cache.map { (k,v)->Record.pack(k.first,k.second,v) }
    fun close() { worker.executor.execute {db.close()};worker.close() }
}

fun migrate(old:Map<String,Map<String,*>>):List<Record> {
    val result=old.flatMap { (section,map)->map.map { (k,v)->Record.pack(section,k,requireNotNull(v)) } }.toMutableList()
    val prefs=old["lunora"]
    val day=prefs?.get("day") as? String
    val bits=prefs?.get("blocks") as? Int?:0
    if(day!=null) for(i in 0..3) {
        val key=Task(day,i).key
        if(bits and (1 shl i)!=0 && old["learning"]?.containsKey(key)!=true)
            result.add(Record.pack("learning",key,"done"))
    }
    if(old["learning"]?.containsKey("start")!=true)
        result.add(Record.pack("learning","start",java.time.LocalDate.now().toEpochDay()))
    return result
}

class Section(private val store:Storage,private val section:String) {
    val all get()=store.cache.filterKeys {it.first==section}.mapKeys {it.key.second}
    fun contains(k:String)=store.cache.containsKey(section to k)
    private fun read(k:String)=store.cache[section to k]
    fun getString(k:String,d:String)=read(k) as? String?:d
    fun getInt(k:String,d:Int)=read(k) as? Int?:d
    fun getLong(k:String,d:Long)=read(k) as? Long?:d
    fun getFloat(k:String,d:Float)=read(k) as? Float?:d
    fun getBoolean(k:String,d:Boolean)=read(k) as? Boolean?:d
    @Suppress("UNCHECKED_CAST")
    fun getStringSet(k:String,d:Set<String>)=read(k) as? Set<String>?:d
    fun edit()=Changes()
    inner class Changes {
        private val batch=mutableMapOf<String,Record>()
        private fun change(k:String,v:Any):Changes { batch[k]=Record.pack(section,k,v);return this }
        fun putString(k:String,v:String)=change(k,v)
        fun putBoolean(k:String,v:Boolean)=change(k,v)
        fun putLong(k:String,v:Long)=change(k,v)
        fun putInt(k:String,v:Int)=change(k,v)
        fun putFloat(k:String,v:Float)=change(k,v)
        fun putStringSet(k:String,v:Set<String>)=change(k,v)
        fun apply()=store.put(batch.values.toList())
    }
}
