package com.yojanasathi.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.data.ApiClient
import com.yojanasathi.app.data.JobPosting
import com.yojanasathi.app.data.OfficialSource
import com.yojanasathi.app.ui.AppViewModel
import com.yojanasathi.app.ui.Dropdown
import com.yojanasathi.app.ui.SkeletonList
import com.yojanasathi.app.ui.theme.Teal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
fun JobsScreen(vm: AppViewModel, central: Boolean, onSwitchScope: ()->Unit, onOpen: (JobPosting)->Unit) {
    val allJobsLabel = stringResource(R.string.job_all)
    var allStates by remember { mutableStateOf(false) }
    val scope = if (allStates) "ALL" else if (central) "CENTRAL" else "STATE"
    val state = if (central) null else vm.homeState
    var query by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var qualification by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var employmentType by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var savedOnly by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(0) }
    var refresh by remember { mutableStateOf(0) }
    var jobs by remember { mutableStateOf<List<JobPosting>>(emptyList()) }
    var sources by remember { mutableStateOf<List<OfficialSource>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(scope,state,query,district,qualification,category,employmentType,statusFilter,page,refresh) {
        loading=true; error=false
        if (query.isNotBlank()) delay(250)
        try { jobs=ApiClient.service.jobs(scope,state,query.ifBlank { null },page,employmentType,category.ifBlank { null },
            district.ifBlank { null },qualification.ifBlank { null },statusFilter) }
        catch (e:CancellationException) { throw e }
        catch (e:Exception) { jobs=emptyList(); error=true }
        finally { loading=false }
    }
    LaunchedEffect(scope,state,refresh) {
        sources = emptyList()
        try { sources=ApiClient.service.jobSources(if(scope=="ALL") "ALL" else scope,state) }
        catch (e:CancellationException) { throw e }
        catch (e:Exception) {
            // Direct official links remain useful even if the app server is temporarily down.
            sources = if(central) listOf(
                OfficialSource("UPSC",null,"JOB","https://www.upsc.gov.in/advertisements/","LINK"),
                OfficialSource("National Career Service",null,"JOB","https://www.ncs.gov.in/pages/govt-job-vacancies.aspx","LINK"),
                OfficialSource("SSC",null,"JOB","https://ssc.gov.in/","LINK")
            ) else when(state) {
                "TS" -> listOf(OfficialSource("Telangana Public Service Commission","TS","JOB","https://www.tgpsc.gov.in/","LINK"),
                    OfficialSource("Hyderabad district recruitment","TS","JOB","https://hyderabad.telangana.gov.in/notice_category/recruitment/","LINK"))
                "AP" -> listOf(OfficialSource("Andhra Pradesh PSC","AP","JOB","https://psc.ap.gov.in/","LINK"))
                else -> emptyList()
            }
        }
    }
    val context=LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(selected=!central&&!allStates,onClick={allStates=false;if(central) onSwitchScope()},label={Text(stringResource(R.string.home_state_jobs))})
            FilterChip(selected=central&&!allStates,onClick={allStates=false;if(!central) onSwitchScope()},label={Text(stringResource(R.string.nav_central))})
            FilterChip(selected=allStates,onClick={allStates=true},label={Text(stringResource(R.string.all_states))})
        }
        if(!central&&!allStates) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(stringResource(R.string.state),style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(top=10.dp))
            StatePicker(vm)
        }
        OutlinedTextField(query,{query=it;page=0}, label={Text(stringResource(R.string.job_search))},
            singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(district,{district=it;page=0},label={Text(stringResource(R.string.district))},
                singleLine=true,modifier=Modifier.weight(1f))
            OutlinedTextField(qualification,{qualification=it;page=0},label={Text(stringResource(R.string.job_qualification))},
                singleLine=true,modifier=Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(category,{category=it;page=0},label={Text(stringResource(R.string.job_category))},
                singleLine=true,modifier=Modifier.weight(1f))
            Dropdown(
                title = stringResource(R.string.job_type),
                value = employmentType.orEmpty(),
                options = listOf("", "PERMANENT", "CONTRACT", "TEMPORARY", "OUTSOURCING", "WALK_IN", "APPRENTICESHIP", "INTERNSHIP", "PART_TIME", "PROJECT"),
                label = { it.ifBlank { allJobsLabel }.replace('_',' ') },
                onSelect = { employmentType=it.ifBlank { null };page=0 },
                modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            FilterChip(selected=!savedOnly,onClick={savedOnly=false},label={Text(stringResource(R.string.job_all))})
            FilterChip(selected=savedOnly,onClick={savedOnly=true},label={Text(stringResource(R.string.job_saved))})
            FilterChip(selected=statusFilter=="OPEN",onClick={statusFilter=if(statusFilter=="OPEN") null else "OPEN";page=0},label={Text("Open")})
            FilterChip(selected=statusFilter=="UPCOMING",onClick={statusFilter=if(statusFilter=="UPCOMING") null else "UPCOMING";page=0},label={Text("Upcoming")})
            FilterChip(selected=employmentType=="WALK_IN",onClick={employmentType=if(employmentType=="WALK_IN") null else "WALK_IN";page=0},label={Text("Walk-in")})
            TextButton(onClick={refresh++}) { Text(stringResource(R.string.retry)) }
        }
        if(loading) SkeletonList(3)
        else LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=20.dp)) {
            if(error) item { Text(stringResource(R.string.err_backend_unavailable),color=MaterialTheme.colorScheme.error) }
            val visible = if(savedOnly) jobs.filter { it.id.toString() in vm.savedJobIds } else jobs
            if(visible.isEmpty()&&!error) item {
                Surface(color=Color(0xFFE8F3EF),shape=RoundedCornerShape(16.dp)) {
                    Text(stringResource(if(savedOnly) R.string.job_no_saved else R.string.job_none),modifier=Modifier.padding(16.dp))
                }
            }
            items(visible,key={it.id}) { job ->
                Card(onClick={onOpen(job)},shape=RoundedCornerShape(18.dp),
                    colors=CardDefaults.cardColors(containerColor=Color.White)) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            Text(job.organization.orEmpty(),color=Teal,style=MaterialTheme.typography.labelLarge, modifier=Modifier.weight(1f))
                            Text(
                                listOfNotNull(job.publicationStatus?.takeIf { it.isNotBlank() }?.replace('_',' '),
                                    job.status?.takeIf { it.isNotBlank() }?.replace('_',' ')).joinToString(" · "),
                                style=MaterialTheme.typography.labelSmall,color=Teal)
                        }
                        Text(job.title.orEmpty(),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        Text(job.employmentType?.takeIf { it!="UNKNOWN" }?.replace('_',' ') ?: stringResource(R.string.job_confirm),
                            style=MaterialTheme.typography.bodySmall)
                        job.qualification?.takeIf {it.isNotBlank()}?.let {Text(it,style=MaterialTheme.typography.bodyMedium)}
                        job.vacancies?.let { Text(stringResource(R.string.job_vacancies)+": "+it,style=MaterialTheme.typography.bodySmall) }
                        Text(stringResource(R.string.job_deadline)+": "+(job.deadline?:stringResource(R.string.job_confirm)),style=MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(onClick={onOpen(job)},modifier=Modifier.weight(1f)) {Text(stringResource(R.string.job_view))}
                            OutlinedButton(onClick={vm.toggleSavedJob(job.id)}) {Text(stringResource(if(job.id.toString() in vm.savedJobIds) R.string.job_saved else R.string.job_save))}
                        }
                    }
                }
            }
            if(jobs.size==50||page>0) item {
                Row {
                    TextButton(onClick={page--},enabled=page>0){Text("←")}
                    Text(" "+(page+1)+" ",modifier=Modifier.padding(12.dp))
                    TextButton(onClick={page++},enabled=jobs.size==50){Text("→")}
                }
            }
            item {Text(stringResource(R.string.job_official_sources),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)}
            item {Text(stringResource(R.string.job_source_note),style=MaterialTheme.typography.bodySmall)}
            items(sources) { source ->
                OutlinedCard(onClick={openOfficial(context,source.url)},modifier=Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(15.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text(source.name.orEmpty(),modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
                        Text("↗",color=Teal)
                    }
                }
            }
            if(sources.isEmpty()) item {Text(stringResource(R.string.job_no_sources),style=MaterialTheme.typography.bodySmall)}
        }
    }
}

@Composable
fun JobDetailScreen(job:JobPosting, vm:AppViewModel) {
    val context=LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Surface(shape=RoundedCornerShape(20.dp),color=Color(0xFFE4F3EC)) {
            Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(job.organization.orEmpty(),color=Teal,fontWeight=FontWeight.Bold)
                Text(job.title.orEmpty(),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold)
                Text(job.status.orEmpty().replace('_',' '),color=Teal)
            }
        }
        val fields=listOf(
            R.string.job_notice to job.notificationNumber, R.string.job_vacancies to job.vacancies?.toString(),
            R.string.job_qualification to job.qualification, R.string.job_age to job.ageRequirements,
            R.string.job_pay to job.payScale,R.string.job_fee to job.applicationFee,
            R.string.job_start to job.startDate,R.string.job_deadline to job.deadline,
            R.string.job_selection to job.selectionProcess,R.string.job_details to job.details,
            R.string.job_verified to job.verifiedOn,R.string.district to job.district,
            R.string.job_source to job.sourceName,R.string.job_type to job.employmentType
        )
        fields.forEach { (label,value)->
            Column(verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(stringResource(label),color=Teal,style=MaterialTheme.typography.labelLarge,fontWeight=FontWeight.Bold)
                Text(value?.takeIf{it.isNotBlank()}?:stringResource(R.string.job_confirm))
            }
            HorizontalDivider(color=Color(0xFFE0E9E4))
        }
        OutlinedButton(onClick={openOfficial(context,job.officialUrl)},modifier=Modifier.fillMaxWidth()) {Text(stringResource(R.string.job_notice))}
        Button(onClick={openOfficial(context,job.applyUrl?.takeIf{it.isNotBlank()}?:job.officialUrl)},modifier=Modifier.fillMaxWidth(),
            enabled=job.status!="CLOSED") {Text(stringResource(R.string.job_apply))}
        OutlinedButton(onClick={vm.toggleSavedJob(job.id)},modifier=Modifier.fillMaxWidth()) {
            Text(stringResource(if(job.id.toString() in vm.savedJobIds) R.string.job_saved else R.string.job_save))
        }
        Text(stringResource(R.string.job_source_note),style=MaterialTheme.typography.bodySmall)
    }
}
private fun openOfficial(context:android.content.Context, raw:String?) {
    runCatching {
        val uri=Uri.parse(raw.orEmpty())
        val host=uri.host.orEmpty().lowercase()
        if(uri.scheme=="https"&&(host.endsWith(".gov.in")||host.endsWith(".nic.in"))&&uri.userInfo==null)
            context.startActivity(Intent(Intent.ACTION_VIEW,uri))
    }
}
