package fr.lunora

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Lunora() }
    }
}

class Library(private val app: Application): AndroidViewModel(app) {
    val prefs = app.getSharedPreferences("lunora",0)
    private val root = app.filesDir.resolve("courses")
    var courses by mutableStateOf(listOf<Course>())
    var busy by mutableStateOf(false)
    var message by mutableStateOf("")
    var theme by mutableIntStateOf(prefs.getInt("theme",2))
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

private val palettes = listOf(
    lightColorScheme(primary=Color(0xff9a412d),background=Color(0xfffff7f0),surfaceContainer=Color(0xffffe7d8)),
    lightColorScheme(primary=Color(0xff16614c),background=Color(0xfff3faf0),surfaceContainer=Color(0xffdcefe1)),
    darkColorScheme(primary=Color(0xff9cdfff),background=Color(0xff091329),surfaceContainer=Color(0xff152643),onPrimary=Color(0xff052439))
)
@Composable fun Lunora(vm: Library = viewModel()) {
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val course=vm.courses.find { it.id==selected }
    var deleting by remember { mutableStateOf<Course?>(null) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) vm.load(it)
    }
    MaterialTheme(colorScheme=palettes[vm.theme]) {
        deleting?.let { c ->
            AlertDialog(onDismissRequest={deleting=null},title={Text("Retirer ce cours ?")},
                text={Text("Les pages et pistes de « ${c.title} » seront supprimées de Lunora. Le ZIP original et ta position de lecture seront conservés.")},
                dismissButton={TextButton({deleting=null}) { Text("Annuler") }},
                confirmButton={TextButton({ deleting=null; vm.remove(c) }) { Text("Retirer") }})
        }
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Box(Modifier.safeDrawingPadding()) {
                if (course!=null) {
                    BackHandler { selected=-1 }
                    key(course.id) { Reader(course,vm) { selected=-1 } }
                } else {
                    val resume=vm.courses.find { it.id==vm.last } ?: vm.courses.find { it.id==1 } ?: vm.courses.firstOrNull()
                    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        item {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Image(painterResource(R.drawable.lunora),null,Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)))
                                Spacer(Modifier.width(10.dp))
                                Text("Lunora",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text("日本語   A1",color=MaterialTheme.colorScheme.primary)
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                listOf("Lueur","Matcha","Yoru").forEachIndexed { index,name ->
                                    FilterChip(vm.theme==index,{
                                        vm.theme=index
                                        vm.prefs.edit().putInt("theme",index).apply()
                                    },{ Text(name) })
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainer),
                                verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Text(if(resume==null) "Bienvenue !" else resume.title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                                    Text(if(resume==null) "Importe ton premier cours pour écouter les dialogues hors ligne." else
                                        "Page ${vm.page(resume)+1} sur ${resume.pages.size}",style=MaterialTheme.typography.bodyMedium)
                                    if(resume!=null) Button({selected=resume.id}) { Text(if(vm.last==resume.id) "Reprendre" else "Commencer") }
                                }
                                val art=ImageBitmap.imageResource(R.drawable.nolu)
                                Canvas(Modifier.width(110.dp).height(175.dp)) {
                                    drawImage(art,srcOffset=IntOffset(vm.theme*512,0),srcSize=IntSize(512,815),
                                        dstSize=IntSize(size.width.toInt(),size.height.toInt()))
                                }
                            }
                        }
                        item {
                            Text("Mes cours",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                            Text("${vm.courses.count { it.id>0 }} / 18 leçons · ${vm.courses.sumOf { it.tracks.size }} pistes")
                            if(vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=12.dp))
                            else OutlinedButton({ picker.launch(arrayOf("application/zip","application/x-zip-compressed","application/octet-stream")) },
                                Modifier.fillMaxWidth().padding(top=10.dp)) { Text("Importer des packs ZIP") }
                            if(vm.message.isNotEmpty()) Text(vm.message)
                        }
                        items(vm.courses,key={it.id}) { c ->
                            Card(onClick={selected=c.id},modifier=Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.title,fontWeight=FontWeight.Bold)
                                        val bytes=remember(c) { c.dir.listFiles().orEmpty().sumOf { it.length() } }
                                        Text("${c.pages.size} pages · ${c.tracks.size} pistes · ${bytes/1000000} Mo",style=MaterialTheme.typography.bodyMedium)
                                    }
                                    TextButton({deleting=c},enabled=!vm.busy) { Text("Retirer") }
                                    Text("›",color=MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
