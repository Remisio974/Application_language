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
    override fun onStop() { if(library.ready) library.study.stop(); super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            when {
                library.failed -> androidx.compose.material3.Text("Ouverture impossible. Les données d’origine ont été conservées.")
                !library.ready -> androidx.compose.material3.CircularProgressIndicator()
                else -> key(library.generation) {
                    Lunora(library)
                    if(library.storage.failure) androidx.compose.material3.AlertDialog(
                        onDismissRequest={library.storage.failure=false},
                        title={androidx.compose.material3.Text("Écriture impossible")},
                        text={androidx.compose.material3.Text("Libère de l’espace et exporte ta progression avant de fermer Lunora.")},
                        confirmButton={androidx.compose.material3.TextButton({library.storage.failure=false}){androidx.compose.material3.Text("Compris")}})
                }
            }
        }
    }
}

class Library(private val app: Application): AndroidViewModel(app) {
    var dialogues by mutableStateOf<Scripts>(emptyMap())
    val storage=Storage(app)
    var ready by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var generation by mutableIntStateOf(0)
    lateinit var study:Study
    override fun onCleared() { if(::study.isInitialized) study.close(); storage.close() }
    val prefs=Section(storage,"lunora")
    private val root = app.filesDir.resolve("courses")
    var courses by mutableStateOf(listOf<Course>())
    var busy by mutableStateOf(false)
    var message by mutableStateOf("")
    var last by mutableIntStateOf(prefs.getInt("last",-1))
    private fun reload() {
        if(::study.isInitialized) study.close()
        study=Study(app,Section(storage,"learning"))
        last=prefs.getInt("last",-1)
        generation++
        ready=true
    }
    init {
        viewModelScope.launch {
            try {
                storage.open()
                dialogues=withContext(Dispatchers.IO) {
                    runCatching { scripts(app.filesDir.resolve("scripts.json").readText()) }.getOrDefault(emptyMap())
                }
                reload();load(emptyList())
            }
            catch(e:Exception) { failed=true }
        }
    }
    fun restore(data:List<Record>) {
        if(busy) return
        busy=true
        ready=false
        viewModelScope.launch {
            try { storage.replace(data);reload();message="Progression restaurée" }
            catch(e:Exception) { ready=true;message="Restauration impossible" }
            finally {
                busy=false
                android.widget.Toast.makeText(app,message,android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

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
