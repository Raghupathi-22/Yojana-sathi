package com.yojanasathi.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yojanasathi.app.R
import com.yojanasathi.app.ui.AppViewModel
import com.yojanasathi.app.ui.theme.Teal

private val Ink=Color(0xFF102C2A)
private val Mint=Color(0xFFE4F3EC)
private val Paper=Color(0xFFF5F8F6)
private val Gold=Color(0xFFFFDE91)

@Composable
fun HomeScreen(vm: AppViewModel, onCheck: () -> Unit, onChat: () -> Unit, onBrowse: () -> Unit,
               onLatest: () -> Unit, onTrack: () -> Unit, onStateJobs: () -> Unit, onCentralJobs: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Paper).verticalScroll(rememberScrollState())
        .padding(horizontal=18.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=16.dp), verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.ic_launcher), contentDescription=null, modifier=Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)))
            Column(Modifier.weight(1f)) {
                Text("Yojana Sathi",fontSize=21.sp,fontWeight=FontWeight.ExtraBold,color=Ink)
                Text(stringResource(R.string.home_brand_line),style=MaterialTheme.typography.labelMedium,color=Color(0xFF58716A))
            }
            StatePicker(vm)
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF07584F),Color(0xFF0E8073))))) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color.White.copy(alpha=.09f),radius=size.width*.32f,center=Offset(size.width*.99f,size.height*.16f))
                drawCircle(Color.White.copy(alpha=.10f),radius=size.width*.24f,center=Offset(size.width*.95f,size.height*.15f),style=Stroke(2.dp.toPx()))
                drawCircle(Color(0xFFFFE59A).copy(alpha=.16f),radius=size.width*.31f,center=Offset(size.width*.86f,size.height*.99f))
            }
            Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Surface(color=Gold,shape=RoundedCornerShape(50)) {
                    Text(stringResource(R.string.home_free), color=Ink, fontWeight=FontWeight.Bold,
                        style=MaterialTheme.typography.labelMedium,modifier=Modifier.padding(horizontal=12.dp,vertical=6.dp))
                }
                Text(stringResource(R.string.home_hero),fontSize=29.sp,lineHeight=34.sp,
                    fontWeight=FontWeight.ExtraBold,color=Color.White)
                Text(stringResource(R.string.home_hero_sub),color=Color(0xFFD6F3EC),style=MaterialTheme.typography.bodyMedium)
                Button(onClick=onCheck,modifier=Modifier.fillMaxWidth().padding(top=4.dp).heightIn(min=52.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=Gold,contentColor=Ink),
                    shape=RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.check),fontWeight=FontWeight.Bold); Spacer(Modifier.weight(1f)); Text("→",fontSize=24.sp)
                }
            }
        }
        SectionHeading(stringResource(R.string.home_services))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            HomeTile(stringResource(R.string.chat),stringResource(R.string.home_chat_sub),"chat",Color(0xFFE8E4FC),Color(0xFF5945A0),onChat, Modifier.weight(1f))
            HomeTile(stringResource(R.string.browse),stringResource(R.string.home_browse_sub),"list",Mint,Teal,onBrowse,Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            HomeTile(stringResource(R.string.home_latest),stringResource(R.string.home_latest_sub),"clock",Color(0xFFFFF0D1),Color(0xFF8B5D13),onLatest,Modifier.weight(1f))
            HomeTile(stringResource(R.string.track),stringResource(R.string.home_track_sub),"check",Color(0xFFE4EFFA),Color(0xFF235D8C),onTrack,Modifier.weight(1f))
        }
        SectionHeading(stringResource(R.string.home_jobs))
        JobTile(stringResource(R.string.home_state_jobs),vm.stateLabel(),stringResource(R.string.home_state_jobs_sub),onStateJobs)
        JobTile(stringResource(R.string.home_central_jobs),stringResource(R.string.home_all_india),stringResource(R.string.home_central_jobs_sub),onCentralJobs)
        Surface(color=Mint,shape=RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Glyph("check",Teal,Modifier.size(21.dp))
                    Text(stringResource(R.string.home_safe),fontWeight=FontWeight.Bold,color=Ink)
                }
                Text(stringResource(R.string.footer),style=MaterialTheme.typography.bodySmall,color=Color(0xFF3B6258))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable fun StatePicker(vm: AppViewModel) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(shape=RoundedCornerShape(50),color=Mint,modifier=Modifier.clickable { expanded=true }) {
            Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(vm.stateLabel(),color=Ink,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.labelLarge,maxLines=1)
                Text(" ▾",color=Teal)
            }
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
            vm.availableStates().forEach { state ->
                DropdownMenuItem(text={Text(state.name)},onClick={vm.selectHomeState(state.code);expanded=false})
            }
        }
    }
}
@Composable private fun SectionHeading(title:String) {
    Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=Ink)
}
@Composable private fun HomeTile(title:String,sub:String,icon:String,bg:Color,fg:Color,onClick:()->Unit, modifier:Modifier) {
    Card(onClick=onClick,modifier=modifier.heightIn(min=148.dp),shape=RoundedCornerShape(20.dp),
        colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=1.dp)) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).background(bg,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center) {
                    Glyph(icon,fg,Modifier.size(23.dp))
                }
                Spacer(Modifier.weight(1f));Text("↗",color=fg,fontSize=20.sp)
            }
            Text(title,style=MaterialTheme.typography.titleMedium,color=Ink,fontWeight=FontWeight.Bold)
            Text(sub,style=MaterialTheme.typography.bodySmall,color=Color(0xFF60736C))
        }
    }
}
@Composable private fun JobTile(title:String,tag:String,sub:String,onClick:()->Unit) {
    Card(onClick=onClick,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(19.dp),
        colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(defaultElevation=1.dp)) {
        Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(56.dp).background(Mint,RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center) {
                Glyph("job",Teal,Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text(tag,style=MaterialTheme.typography.labelSmall,color=Teal,fontWeight=FontWeight.Bold)
                Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=Ink)
                Text(sub,style=MaterialTheme.typography.bodySmall,color=Color(0xFF60736C))
            }
            Text("›",fontSize=30.sp,color=Teal)
        }
    }
}
/** Small native vector glyphs: no icon-font dependency or externally hosted images. */
@Composable fun Glyph(type:String,color:Color,modifier:Modifier) {
    Canvas(modifier) {
        val w=size.width; val h=size.height; val sw=w*.085f
        fun line(x1:Float,y1:Float,x2:Float,y2:Float) =
            drawLine(color,Offset(w*x1,h*y1),Offset(w*x2,h*y2),sw,StrokeCap.Round)
        when(type) {
            "home" -> {line(.1f,.44f,.5f,.12f);line(.5f,.12f,.9f,.44f);line(.2f,.39f,.2f,.88f);line(.2f,.88f,.8f,.88f);line(.8f,.88f,.8f,.39f);line(.43f,.88f,.43f,.59f);line(.43f,.59f,.61f,.59f);line(.61f,.59f,.61f,.88f)}
            "clock" -> {drawCircle(color,w*.42f,style=Stroke(sw));line(.5f,.23f,.5f,.52f);line(.5f,.52f,.7f,.62f)}
            "chat" -> {drawRoundRect(color,Offset(w*.1f,h*.12f),Size(w*.8f,h*.65f),androidx.compose.ui.geometry.CornerRadius(w*.12f),style=Stroke(sw));line(.23f,.77f,.17f,.91f);line(.17f,.91f,.42f,.77f);line(.3f,.39f,.7f,.39f);line(.3f,.55f,.59f,.55f)}
            "job" -> {drawRoundRect(color,Offset(w*.08f,h*.32f),Size(w*.84f,h*.56f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=Stroke(sw));line(.33f,.32f,.33f,.15f);line(.33f,.15f,.67f,.15f);line(.67f,.15f,.67f,.32f);line(.1f,.54f,.9f,.54f);line(.5f,.48f,.5f,.62f)}
            "check" -> {drawCircle(color,w*.42f,style=Stroke(sw));line(.27f,.51f,.44f,.68f);line(.44f,.68f,.75f,.33f)}
            else -> {drawRoundRect(color,Offset(w*.13f,h*.08f),Size(w*.74f,h*.84f),androidx.compose.ui.geometry.CornerRadius(w*.08f),style=Stroke(sw));line(.3f,.29f,.7f,.29f);line(.3f,.48f,.7f,.48f);line(.3f,.67f,.58f,.67f)}
        }
    }
}
