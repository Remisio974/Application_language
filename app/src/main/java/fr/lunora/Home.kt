package fr.lunora

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private enum class Tab(val title:String, val icon:String) {
    HOME("Accueil","⌂"), COURSES("Cours","本"), SETTINGS("Paramètres","⚙")
}

@Composable fun Lunora(vm:Library=viewModel()) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while(true) {
            now=LocalDateTime.now()
            delay(1000L*(60-now.second)-now.nano/1000000)
        }
    }
    var auto by remember { mutableStateOf(vm.prefs.getBoolean("auto",true)) }
    var dark by remember { mutableStateOf(vm.prefs.getBoolean("darkPages",true)) }
    var speed by remember { mutableFloatStateOf(vm.prefs.getFloat("speed",1f)) }
    val mood=Ambience.at(now.hour,auto)
    val accent=Color(mood.accent)
    val panel=Color(mood.panel)
    val bg=Color(mood.background)
    val scheme=darkColorScheme(primary=accent,onPrimary=bg,background=bg,surface=bg,
        secondary=accent,surfaceContainer=panel,surfaceContainerHigh=panel,surfaceContainerHighest=panel,
        secondaryContainer=accent.copy(alpha=.18f),onSecondaryContainer=accent,
        onBackground=Color(0xfff5f6ff),onSurface=Color(0xfff5f6ff),onSurfaceVariant=Color(0xffbec8d8))
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val course=vm.courses.find { it.id==selected }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if(it.isNotEmpty()) { tab=Tab.COURSES; vm.load(it) }
    }
    val importFiles:()->Unit={picker.launch(arrayOf("application/zip","application/x-zip-compressed","application/octet-stream"))}
    BackHandler(course!=null || tab!=Tab.HOME) {
        if(course!=null) selected=-1 else tab=Tab.HOME
    }
    MaterialTheme(colorScheme=scheme) {
        Surface(Modifier.fillMaxSize(),color=bg) {
            Column(Modifier.safeDrawingPadding()) {
                if(course!=null) {
                    key(course.id) { Reader(course,vm,dark,speed) {selected=-1} }
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when(tab) {
                            Tab.HOME -> Home(vm,now,importFiles,{tab=Tab.COURSES}) { selected=it }
                            Tab.COURSES -> Courses(vm,importFiles) { selected=it }
                            Tab.SETTINGS -> Settings(auto,dark,speed,
                                { auto=it; vm.prefs.edit().putBoolean("auto",it).apply() },
                                { dark=it; vm.prefs.edit().putBoolean("darkPages",it).apply() },
                                { speed=it; vm.prefs.edit().putFloat("speed",it).apply() })
                        }
                    }
                    NavigationBar(containerColor=bg,windowInsets=WindowInsets(0)) {
                        Tab.entries.forEach { t ->
                            NavigationBarItem(tab==t,{tab=t},icon={Text(t.icon,fontSize=22.sp)},
                                label={Text(t.title)},colors=NavigationBarItemDefaults.colors(selectedTextColor=accent))
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Home(vm:Library,now:LocalDateTime,onImport:()->Unit,
                            browse:()->Unit,open:(Int)->Unit) {
    val c=vm.courses.find { it.id==vm.last } ?: vm.courses.find { it.id==1 } ?: vm.courses.firstOrNull()
    val page=c?.let(vm::page) ?: 0
    val date=now.format(DateTimeFormatter.ofPattern("EEEE d MMMM",Locale.FRENCH))
    val today=now.toLocalDate().toString()
    var mask by remember(today) { mutableIntStateOf(if(vm.prefs.getString("day","")==today) vm.prefs.getInt("blocks",0) else 0) }
    val blocks=listOf("Révision" to 5,"Nouvelle leçon" to 10,"Lecture et écriture" to 5,"Écoute et oral" to 10)
    val minutes=blocks.indices.sumOf { if(mask and (1 shl it)!=0) blocks[it].second else 0 }
    val colors=MaterialTheme.colorScheme
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Image(painterResource(R.drawable.lunora),null,Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.width(10.dp))
            Text("Lunora",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("日本語   A1",color=colors.primary)
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.horizontalGradient(listOf(colors.surfaceContainer,Color(0xff0a234f))))) {
            val art=ImageBitmap.imageResource(R.drawable.nolu)
            Canvas(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.41f).aspectRatio(512f/815)) {
                drawImage(art,srcOffset=IntOffset(1024,0),srcSize=IntSize(512,815),
                    dstSize=IntSize(size.width.toInt(),size.height.toInt()))
                drawRect(Brush.horizontalGradient(listOf(colors.surfaceContainer,Color.Transparent),endX=size.width*.28f))
            }
            Column(Modifier.fillMaxWidth(.61f).padding(start=18.dp,top=22.dp,bottom=22.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(date.replaceFirstChar{it.uppercase()},color=colors.primary,style=MaterialTheme.typography.labelLarge)
                Text(Ambience.at(now.hour,true).greeting+" !",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                Text(if(c==null) "Prêt pour ton premier cours ?" else c.title+" · p. ${page+1}")
                Button({ if(c==null) onImport() else open(c.id) },enabled=!vm.busy,contentPadding=PaddingValues(horizontal=14.dp)) {
                    Text(if(vm.busy) "Chargement…" else if(c==null) "Importer" else if(vm.last==c.id) "Reprendre" else "Commencer")
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Ma séance",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text("$minutes / 30 min",color=colors.primary)
        }
        LinearProgressIndicator(progress={minutes/30f},modifier=Modifier.fillMaxWidth(),trackColor=colors.surfaceContainer)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surfaceContainer)) {
            blocks.forEachIndexed { i,(title,time) ->
                val bit=1 shl i
                Row(Modifier.fillMaxWidth().clickable {
                    mask=mask xor bit
                    vm.prefs.edit().putString("day",today).putInt("blocks",mask).apply()
                }.padding(horizontal=16.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically) {
                    Checkbox(mask and bit!=0,null,colors=CheckboxDefaults.colors(checkedColor=colors.primary,checkmarkColor=colors.background))
                    Text(title,Modifier.weight(1f).padding(horizontal=12.dp))
                    Text("$time min",color=colors.onSurfaceVariant)
                }
            }
        }
        Text(if(minutes==30) "Séance terminée, bravo !" else "Coche chaque activité quand tu l’as terminée.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        OutlinedButton(browse,Modifier.fillMaxWidth()) { Text("Voir mes cours") }
    }
}

@Composable private fun Courses(vm:Library,onImport:()->Unit,open:(Int)->Unit) {
    var deleting by remember { mutableStateOf<Course?>(null) }
    deleting?.let { c ->
        AlertDialog(onDismissRequest={deleting=null},title={Text("Retirer ce cours ?")},
            text={Text("La copie de « ${c.title} » sera supprimée. Le ZIP et ta position de lecture seront conservés.")},
            dismissButton={TextButton({deleting=null}) { Text("Annuler") }},
            confirmButton={TextButton({deleting=null; vm.remove(c)}) { Text("Retirer") }})
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text("Mes cours",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
            Text("${vm.courses.count { it.id>0 }} / 18 leçons · ${vm.courses.sumOf { it.tracks.size }} pistes")
            if(vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=12.dp))
            else OutlinedButton(onImport,Modifier.fillMaxWidth().padding(top=10.dp)) { Text("Importer des packs ZIP") }
            if(vm.message.isNotEmpty()) Text(vm.message)
        }
        items(vm.courses,key={it.id}) { c ->
            Card(onClick={open(c.id)},modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title,fontWeight=FontWeight.Bold)
                        val bytes=remember(c) { c.dir.listFiles().orEmpty().sumOf { it.length() } }
                        Text("Page ${vm.page(c)+1} / ${c.pages.size} · ${c.tracks.size} pistes · ${bytes/1000000} Mo",style=MaterialTheme.typography.bodySmall)
                    }
                    TextButton({deleting=c},enabled=!vm.busy) { Text("Retirer") }
                }
            }
        }
    }
}

@Composable private fun Settings(auto:Boolean,dark:Boolean,speed:Float,
    setAuto:(Boolean)->Unit,setDark:(Boolean)->Unit,setSpeed:(Float)->Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Text("Paramètres",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        Text("Apparence",color=MaterialTheme.colorScheme.primary)
        Setting("Ambiance automatique",if(auto) "Pêche de 6 h à 11 h, menthe de 11 h à 18 h, puis bleu nuit. Le fond reste sombre." else "Bleu nuit toute la journée.",auto,setAuto)
        Setting("Manuel en mode sombre","Désactive cette option pour afficher les couleurs d’origine du manuel.",dark,setDark)
        Text("Audio",color=MaterialTheme.colorScheme.primary)
        Text("Vitesse à l’ouverture d’un cours")
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.horizontalScroll(rememberScrollState())) {
            listOf(.75f,1f,1.25f).forEach { s ->
                FilterChip(speed==s,{setSpeed(s)},{Text(s.toString().replace('.',',')+"×")})
            }
        }
        Text("Lunora  ·  0.2.0",color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun Setting(title:String,detail:String,checked:Boolean,update:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
        .clickable { update(!checked) }.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end=12.dp)) {
            Text(title,fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(detail,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked,null)
    }
}
