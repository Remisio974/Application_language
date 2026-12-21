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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private enum class Tab(val title:String, val icon:String) {
    HOME("Accueil","home"), COURSES("Cours","book"), LEARN("Exercices","cards"), STATS("Progrès","check"), SETTINGS("Réglages","gear")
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
    var mode by remember { mutableStateOf(Appearance.entries.find { it.name==vm.prefs.getString("mode","") } ?: Appearance.AUTO) }
    var animation by remember { mutableStateOf(vm.prefs.getBoolean("intro",true)) }
    var intro by rememberSaveable { mutableStateOf(animation) }
    fun setMode(value:Appearance) {
        mode=value
        vm.prefs.edit().putString("mode",value.name).apply()
    }
    val night=mode.isDark(now.hour)
    val view=LocalView.current
    LaunchedEffect(night,intro,view) {
        val window=(view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val light=!night && !intro
        WindowCompat.getInsetsController(window,view).apply {
            isAppearanceLightStatusBars=light
            isAppearanceLightNavigationBars=light
        }
        if(android.os.Build.VERSION.SDK_INT<35) {
            val bar=if(light) 0xfff4f7fb.toInt() else 0xff0d172c.toInt()
            window.statusBarColor=bar
            window.navigationBarColor=bar
        }
    }
    val mood=Ambience.at(now.hour,auto)
    val accent=if(night) Color(mood.accent) else when(mood) {
        Ambience.DAWN -> Color(0xff345994)
        Ambience.DAY -> Color(0xff315f91)
        Ambience.NIGHT -> Color(0xff315586)
    }
    val panel=if(night) Color(mood.panel) else Color(0xffe7eef9)
    val bg=if(night) Color(mood.background) else Color(0xfff4f7fb)
    val scheme=if(night) darkColorScheme(primary=accent,onPrimary=bg,background=bg,surface=bg,
        secondary=accent,surfaceContainer=panel,surfaceContainerHigh=panel,surfaceContainerHighest=panel,
        secondaryContainer=accent.copy(alpha=.18f),onSecondaryContainer=accent,
        outline=Color(0xff7086a5),outlineVariant=Color(0xff506583),
        onBackground=Color(0xfff5f6ff),onSurface=Color(0xfff5f6ff),onSurfaceVariant=Color(0xffbec8d8))
    else lightColorScheme(primary=accent,onPrimary=Color.White,background=bg,surface=bg,
        secondary=accent,surfaceContainer=panel,surfaceContainerHigh=panel,surfaceContainerHighest=panel,
        secondaryContainer=accent.copy(alpha=.12f),onSecondaryContainer=accent,
        outline=Color(0xff8096af),outlineVariant=Color(0xffc4d2e6),
        onBackground=Color(0xff172447),onSurface=Color(0xff172447),onSurfaceVariant=Color(0xff53657a))
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var active by rememberSaveable { mutableStateOf("") }
    val study=vm.study
    fun learn(route:String) {
        study.root(route)
        tab=Tab.LEARN
    }
    val course=vm.courses.find { it.id==selected }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if(it.isNotEmpty()) { tab=Tab.COURSES; vm.load(it) }
    }
    val importFiles:()->Unit={picker.launch(arrayOf("application/zip","application/x-zip-compressed","application/octet-stream"))}
    BackHandler(course!=null || tab!=Tab.HOME) {
        if(course!=null) {selected=-1; active=""}
        else if(tab==Tab.LEARN && study.route.last().startsWith("daily:")) {study.root();tab=Tab.HOME}
        else if(tab==Tab.LEARN && study.route.size>1) study.back()
        else tab=Tab.HOME
    }
    MaterialTheme(colorScheme=scheme) {
        Surface(Modifier.fillMaxSize(),color=bg) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(accent.copy(alpha=.06f),Color.Transparent,bg))).safeDrawingPadding()) {
                    if(course!=null) {
                        key(course.id) { Reader(course,vm,dark,speed,Task.parse(active)) {selected=-1;active=""} }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Logo(39.dp)
                            Text("Lunora",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            FilledIconButton({ setMode(if(night) Appearance.LIGHT else Appearance.DARK) },
                                colors=IconButtonDefaults.filledIconButtonColors(containerColor=panel,contentColor=accent)) {
                                Glyph(if(night) "sun" else "moon",if(night) "Mode clair" else "Mode sombre")
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            Image(painterResource(R.drawable.jardin),null,
                                Modifier.fillMaxWidth().height(220.dp).align(Alignment.TopCenter),
                                alpha=if(night) .52f else .18f,contentScale=ContentScale.FillBounds)
                            when(tab) {
                                Tab.LEARN -> Classroom(study,now,{study.root();tab=Tab.HOME}) { id->
                                    if(vm.courses.any { it.id==id }) selected=id else tab=Tab.COURSES
                                }
                                Tab.STATS -> Progress(study,now) { title,questions->
                                    learn("menu")
                                    study.test(title,questions)
                                }
                                Tab.HOME -> Home(vm,now,::learn,importFiles,{tab=Tab.COURSES}) { id,task-> active=task?.route.orEmpty(); selected=id }
                                Tab.COURSES -> Courses(vm,importFiles) { selected=it }
                                Tab.SETTINGS -> Settings(vm,mode,::setMode,animation,
                                    { animation=it; vm.prefs.edit().putBoolean("intro",it).apply() },
                                    { intro=true },auto,dark,speed,
                                    { auto=it; vm.prefs.edit().putBoolean("auto",it).apply() },
                                    { dark=it; vm.prefs.edit().putBoolean("darkPages",it).apply() },
                                    { speed=it; vm.prefs.edit().putFloat("speed",it).apply() })
                            }
                        }
                        NavigationBar(containerColor=bg,windowInsets=WindowInsets(0)) {
                            Tab.entries.forEach { t ->
                                NavigationBarItem(tab==t,{if((t==Tab.LEARN && tab==t) || study.route.last().startsWith("daily:")) study.root(); tab=t},icon={Glyph(t.icon)},
                                    label={Text(t.title,fontSize=11.sp,maxLines=1)},colors=NavigationBarItemDefaults.colors(selectedTextColor=accent))
                            }
                        }
                    }
                }
                if(intro) Launch { intro=false }
            }
        }
    }
}

@Composable private fun Home(vm:Library,now:LocalDateTime,learn:(String)->Unit,onImport:()->Unit,
                            browse:()->Unit,open:(Int,Task?)->Unit) {
    val c=vm.courses.find { it.id==vm.last } ?: vm.courses.find { it.id==1 } ?: vm.courses.firstOrNull()
    val page=c?.let(vm::page) ?: 0
    val date=now.format(DateTimeFormatter.ofPattern("EEEE d MMMM",Locale.FRENCH))
    val today=now.toLocalDate().toString()
    val school=vm.study
    val version=school.revision
    val tasks=List(4){Task(today,it)}
    val mask=remember(today,version){tasks.fold(0){acc,t->if(school.done(t)) acc or (1 shl t.index) else acc}}
    var missing by remember {mutableStateOf("")}
    fun launch(t:Task) {
        school.begin(t,school.week)
        if(t.index==0 && school.done(t)) learn("review") else if(t.index==0 || t.index==2) learn(t.route)
        else {
            val id=school.number(t.key+":lesson")
            val target=vm.courses.find {it.id==id}
            if(target==null) missing="Importe la leçon $id puis reprends ce bloc."
            else if(t.index==3 && target.tracks.isEmpty()) missing="Cette leçon ne contient aucune piste. Vérifie le pack."
            else open(id,t)
        }
    }
    if(missing.isNotEmpty()) AlertDialog(onDismissRequest={missing=""},title={Text("Cours indisponible")},
        text={Text(missing)},confirmButton={TextButton({missing="";onImport()}){Text("Importer")}},
        dismissButton={TextButton({missing=""}){Text("Retour")}})
    val blocks=listOf("Révision" to 5,"Nouvelle leçon" to 10,"Lecture et écriture" to 5,"Écoute et oral" to 10)
    val minutes=blocks.indices.sumOf { if(mask and (1 shl it)!=0) blocks[it].second else 0 }
    val colors=MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=19.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min=154.dp)) {
            Nolu(Modifier.align(Alignment.CenterEnd).fillMaxWidth(.44f).widthIn(max=190.dp))
            Column(Modifier.fillMaxWidth(.60f).padding(top=15.dp,bottom=18.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(date.replaceFirstChar{it.uppercase()},color=colors.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                Text(Ambience.at(now.hour,true).greeting+" Rémi !",fontSize=24.sp,fontWeight=FontWeight.Bold)
                Text("Semaine ${school.week} sur 26",color=colors.primary,
                    modifier=Modifier.clickable { learn("plan") }.heightIn(min=32.dp))
            }
        }
        Panel {
            Row(Modifier.fillMaxWidth().clickable(onClick=browse),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                BadgeIcon("book",colors.primary)
                Column(Modifier.weight(1f)) {
                    Text(c?.title ?: "Irodori · A1",fontWeight=FontWeight.Bold)
                    Text(if(c==null) "Importe ton premier cours" else "Irodori · Page ${page+1} sur ${c.pages.size}",
                        style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                }
                Glyph("arrow","Voir mes cours")
            }
            Button({ if(c==null) onImport() else open(c.id,null) },Modifier.fillMaxWidth(),enabled=!vm.busy) {
                Glyph(if(c==null) "plus" else "play",modifier=Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if(vm.busy) "Chargement…" else if(c==null) "Importer" else if(vm.last==c.id) "Reprendre" else "Commencer")
            }
        }
        val previous=List(4){ Task(now.toLocalDate().minusDays(1).toString(),it) }.filter { school.text(it.key)=="open" }
        previous.forEach { t-> Link("Reprendre hier",blocks[t.index].first,"repeat"){launch(t)} }
        val week=school.week
        Link("Semaine $week sur 26",school.goal(week),"cards") { learn("plan") }
        Text("Ma séance",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surfaceContainer).border(1.dp,colors.outlineVariant,RoundedCornerShape(22.dp)).padding(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("$minutes / 30 min prévues",Modifier.weight(1f),fontWeight=FontWeight.Bold)
                Text("${mask.countOneBits()} sur 4",color=colors.primary)
            }
            LinearProgressIndicator(progress={minutes/30f},modifier=Modifier.fillMaxWidth().padding(vertical=10.dp),
                trackColor=colors.primary.copy(alpha=.14f))
            blocks.forEachIndexed { i,(title,time) ->
                val bit=1 shl i
                val t=tasks[i]
                val state=when(school.text(t.key)) {
                    "done"->"✓ Terminé"
                    "empty"->"✓ À jour"
                    "open"->"Reprendre"
                    else->"À faire"
                }
                Row(Modifier.fillMaxWidth().clickable(enabled=!vm.busy){launch(t)}.heightIn(min=62.dp),verticalAlignment=Alignment.CenterVertically) {
                    BadgeIcon(listOf("cards","book","pen","audio")[i],
                        colors.primary)
                    Column(Modifier.weight(1f).padding(horizontal=10.dp)) {
                        Text(title,fontWeight=FontWeight.Medium,fontSize=14.sp)
                        Text(state,color=if(mask and bit!=0) colors.primary else colors.onSurfaceVariant,fontSize=12.sp)
                    }
                    Text("$time min",color=colors.onSurfaceVariant,fontSize=12.sp)
                    Glyph("arrow","Ouvrir")
                }
                if(i<3) HorizontalDivider(color=colors.onSurface.copy(alpha=.08f))
            }
        }
        Text(if(minutes==30) "Séance terminée, bravo !" else "Choisis une activité. Ta progression est enregistrée automatiquement.",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)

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
            Text("Irodori · A1 · ${vm.courses.count { it.id>0 }} / 18 leçons · ${vm.courses.sumOf { it.tracks.size }} pistes")
            vm.courses.find { it.id==vm.last }?.let { c ->
                Heading("En cours")
                val n=vm.page(c)+1
                val fraction=n.toFloat()/c.pages.size
                Card(onClick={open(c.id)},modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(c.title,fontWeight=FontWeight.Bold)
                        Text("Page $n sur ${c.pages.size} · ${(fraction*100).toInt()} %")
                        LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth().padding(vertical=10.dp))
                        Text("Reprendre la leçon",color=MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Bookmarks(vm,onImport,open)
            ScriptImport(vm)
            Heading("Bibliothèque")
            if(vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=12.dp))
            else Button(onImport,Modifier.fillMaxWidth()) { Glyph("plus"); Text("  Importer des packs ZIP") }
            if(vm.message.isNotEmpty()) Text(vm.message)
        }
        items(vm.courses,key={it.id}) { c ->
            Card(onClick={open(c.id)},modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    BadgeIcon("book",MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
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

@Composable private fun Settings(vm:Library,mode:Appearance,setMode:(Appearance)->Unit,animation:Boolean,setAnimation:(Boolean)->Unit,
    replay:()->Unit,auto:Boolean,dark:Boolean,speed:Float,
    setAuto:(Boolean)->Unit,setDark:(Boolean)->Unit,setSpeed:(Float)->Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=19.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Réglages",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        Panel {
        Text("Apparence",fontWeight=FontWeight.Bold,fontSize=19.sp)
        Choices(Appearance.entries.map { it.title },mode.ordinal) { setMode(Appearance.entries[it]) }
        Setting("Ambiance au fil du jour","Nuances de bleu selon l’heure",auto,setAuto)
        Setting("Manuel en mode sombre","Pour les pages Irodori",dark,setDark)
        }
        Panel {
        Text("Au démarrage",fontWeight=FontWeight.Bold,fontSize=19.sp)
        Setting("Animation de la lune","À l’ouverture de Lunora",animation,setAnimation)
        TextButton(replay) { Glyph("repeat"); Text("  Revoir l’animation") }
        }
        Panel {
        Text("Audio",fontWeight=FontWeight.Bold,fontSize=19.sp)
        Text("Vitesse de lecture par défaut")
        val speeds=listOf(.75f,1f,1.25f)
        Choices(listOf("0,75 ×","1 ×","1,25 ×"),speeds.indexOf(speed)) { setSpeed(speeds[it]) }
        }
        Backups(vm)
    }
}

@Composable private fun Choices(labels:List<String>,selected:Int,choose:(Int)->Unit) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surfaceContainer).padding(5.dp)) {
        labels.forEachIndexed { index,title ->
            val active=index==selected
            TextButton({ choose(index) },Modifier.weight(1f),shape=RoundedCornerShape(14.dp),
                contentPadding=PaddingValues(2.dp),colors=ButtonDefaults.textButtonColors(
                    containerColor=if(active) colors.primary else Color.Transparent,
                    contentColor=if(active) colors.onPrimary else colors.onSurfaceVariant)) { Text(title) }
        }
    }
}

@Composable private fun Heading(title:String) {
    Text(title,Modifier.padding(top=20.dp,bottom=10.dp),fontWeight=FontWeight.Bold,fontSize=20.sp)
}

@Composable private fun BadgeIcon(name:String,color:Color) {
    Box(Modifier.size(35.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha=.14f)),contentAlignment=Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides color) { Glyph(name) }
    }
}

@Composable private fun Setting(title:String,detail:String,checked:Boolean,update:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
        .toggleable(checked,role=Role.Switch,onValueChange=update).padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end=12.dp)) {
            Text(title,fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(detail,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked,null)
    }
}
