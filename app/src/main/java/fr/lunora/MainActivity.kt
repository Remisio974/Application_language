package fr.lunora

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.activity.compose.*
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    private val library by viewModels<Library>()
    override fun onStop() { library.study.stop(); super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Lunora(library) }
    }
}

class Library(private val app: Application): AndroidViewModel(app) {
    val study=Study(app)
    override fun onCleared() { study.close() }
    val prefs = app.getSharedPreferences("lunora",0)
    private val root = app.filesDir.resolve("courses")
    var courses by mutableStateOf(listOf<Course>())
    var busy by mutableStateOf(false)
    var message by mutableStateOf("")
    var last by mutableIntStateOf(prefs.getInt("last",-1))
    init { load(emptyList()) }

    fun load(uris: List<Uri>) {
        if (busy) return
        busy=true
        message=""
        viewModelScope.launch {
            var count=0
            val errors = mutableListOf<String>()
            val list = withContext(Dispatchers.IO) {
                for (uri in uris) {
                    try {
                        count+=app.contentResolver.openInputStream(uri)!!.use { Packs.importZip(root,it) }
                    } catch (e: Exception) {
                        errors += if (e is IllegalArgumentException) e.message ?: "Format incorrect" else "Archive illisible ou stockage insuffisant"
                    }
                }
                root.listFiles().orEmpty().filter { it.name.startsWith("L") }.mapNotNull {
                    runCatching { Packs.read(it) }.getOrNull()
                }.sortedBy { it.id }
            }
            courses=list
            if (uris.isNotEmpty()) message = "Nouveaux cours : $count" +
                (errors.firstOrNull()?.let { " · $it" } ?: "")
            busy=false
        }
    }
    fun remove(course: Course) {
        if(busy) return
        busy=true
        viewModelScope.launch {
            val ok=withContext(Dispatchers.IO) { course.dir.deleteRecursively() }
            if(ok) courses=courses-course
            message=if(ok) "Cours retiré" else "Suppression impossible"
            busy=false
        }
    }
    fun page(c: Course) = prefs.getInt("page${c.id}",0).coerceIn(c.pages.indices)
    fun save(c: Course,p: Int) {
        last=c.id
        prefs.edit().putInt("last",last).putInt("page${c.id}",p).apply()
    }
}
