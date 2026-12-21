package fr.lunora

import java.time.LocalDate

data class Task(val day:String,val index:Int) {
    val key="task:$day:$index"
    val route get()="daily:$day:$index"
    companion object {
        fun parse(route:String):Task? {
            val parts=route.split(':')
            if(parts.size!=3 || parts.first()!="daily") return null
            return runCatching { Task(LocalDate.parse(parts[1]).toString(),parts[2].toInt()) }.getOrNull()
        }
    }
}

fun audioPage(pages:List<List<Zone>>,from:Int):Int? =
    (pages.indices.drop(from)+pages.indices.take(from)).firstOrNull { n->pages[n].any {it.ids.isNotEmpty()} }

fun Study.done(task:Task)=text(task.key) in setOf("done","empty")
fun Study.begin(task:Task,weekNumber:Int) {
    if(text(task.key)!="") return
    save(task.key+":week",weekNumber.toString())
    save(task.key+":lesson",lesson(weekNumber).toString())
    if(task.index==0) {
        val batch=pending(System.currentTimeMillis()).map { it.id }
        save(task.key+":cards",org.json.JSONArray(batch).toString())
        if(batch.isEmpty()) {save(task.key,"empty");return}
    }
    save(task.key,"open")
}
fun Study.remaining(task:Task):List<Entry> {
    val ids=org.json.JSONArray(text(task.key+":cards","[]"))
    val byId=entries.associateBy {it.id}
    return (0 until ids.length()).mapNotNull { byId[ids.getString(it)] }
}
fun Study.finish(task:Task) {
    if(!done(task)) save(task.key,"done")
}
