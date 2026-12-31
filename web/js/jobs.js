const jobTranslations={
 en:{tabJobs:"Government jobs",jobsState:"My state jobs",jobsCentral:"Central government jobs",jobsSearch:"Search jobs or qualification",jobsRefresh:"Refresh",jobsSources:"Official recruitment portals",jobsDisclaimer:"Coverage is limited; verify the official notification before applying."},
 hi:{tabJobs:"सरकारी नौकरियाँ",jobsState:"मेरे राज्य की नौकरियाँ",jobsCentral:"केंद्र सरकार की नौकरियाँ",jobsSearch:"नौकरी खोजें",jobsRefresh:"ताज़ा करें",jobsSources:"आधिकारिक भर्ती पोर्टल",jobsDisclaimer:"आवेदन से पहले आधिकारिक सूचना जाँचें।"},
 te:{tabJobs:"ప్రభుత్వ ఉద్యోగాలు",jobsState:"నా రాష్ట్ర ఉద్యోగాలు",jobsCentral:"కేంద్ర ప్రభుత్వ ఉద్యోగాలు",jobsSearch:"ఉద్యోగం వెతకండి",jobsRefresh:"రిఫ్రెష్",jobsSources:"అధికారిక నియామక పోర్టల్స్",jobsDisclaimer:"దరఖాస్తు ముందు అధికారిక ప్రకటన చూడండి."}
};
Object.keys(jobTranslations).forEach(k=>Object.assign(I18N[k],jobTranslations[k]));
let jobsPage=0,jobsGeneration=0;
const fallbackSources=(scope,state)=>scope==='CENTRAL'?[
 {name:'UPSC recruitment advertisements',url:'https://www.upsc.gov.in/advertisements/'},
 {name:'National Career Service',url:'https://www.ncs.gov.in/pages/govt-job-vacancies.aspx'},
 {name:'Staff Selection Commission',url:'https://ssc.gov.in/'}
]:state==='TS'?[{name:'Telangana Public Service Commission',url:'https://www.tgpsc.gov.in/'},{name:'Hyderabad district recruitment',url:'https://hyderabad.telangana.gov.in/notice_category/recruitment/'}]
:state==='AP'?[{name:'Andhra Pradesh Public Service Commission',url:'https://psc.ap.gov.in/'}]:[];
async function loadJobs(reset=false){
 if(reset)jobsPage=0;
 const generation=++jobsGeneration;
 const scope=$('jobs-scope').value,state=$('jobs-state').value;
 $('jobs-state').disabled=scope==='CENTRAL';
 const params=new URLSearchParams({scope,state,q:$('jobs-q').value.trim(),page:String(jobsPage)});
 $('jobs-list').textContent='Loading…';
 let sources;
 try {sources=await Api.get('/api/jobs/sources?'+params)} catch(e){sources=fallbackSources(scope,state)}
 if(generation!==jobsGeneration)return;
 $('jobs-sources').innerHTML=sources.map(s=>`<p><a href="${esc(safeUrl(s.url))}" target="_blank" rel="noopener noreferrer">${esc(s.name)} ↗</a></p>`).join('')||'<p class="muted">No source configured for this state.</p>';
 try{
  const list=await Api.get('/api/jobs?'+params);
  if(generation!==jobsGeneration)return;
  $('jobs-list').innerHTML=list.map(j=>`<article class="scheme"><span class="tag">${esc(j.publicationStatus||'')} · ${esc(j.status)}</span><h3>${esc(j.title)}</h3><p>${esc(j.organization)} · ${esc(j.employmentType&&j.employmentType!=='UNKNOWN'?j.employmentType.replaceAll('_',' '):'Employment type: refer to official notification')}</p>
   <p><strong>Qualification:</strong> ${esc(j.qualification||'Refer to official notification.')} · <strong>Vacancies:</strong> ${esc(j.vacancies??'Refer to official notification.')}</p>
   <p><strong>Deadline:</strong> ${esc(j.deadline||'Refer to official notification.')}</p>
   <details><summary>View complete details</summary>${[['District',j.district],['Category',j.jobCategory],['Notification',j.notificationNumber],['Age',j.ageRequirements],['Pay scale',j.payScale],['Fee',j.applicationFee],['Start',j.startDate],['Selection',j.selectionProcess],['Details',j.details],['Source',j.sourceName],['Verified on',j.verifiedOn]].map(([k,v])=>`<p><strong>${esc(k)}:</strong> ${esc(v||'Refer to official notification.')}</p>`).join('')}</details>
   <div class="actions"><a href="${esc(safeUrl(j.officialUrl))}" target="_blank" rel="noopener noreferrer">Official notice ↗</a>
   ${j.status!=='CLOSED'?`<a class="btn" href="${esc(safeUrl(j.applyUrl||j.officialUrl))}" target="_blank" rel="noopener noreferrer">Apply on official website</a>`:''}</div></article>`).join('')||'<p class="notice info">No verified jobs yet. Check the official sources below.</p>';
  $('jobs-prev').disabled=jobsPage===0;$('jobs-next').disabled=list.length<50;$('jobs-page').textContent=String(jobsPage+1);
 }catch(e){if(generation===jobsGeneration)$('jobs-list').innerHTML=`<p class="notice error">${esc(e.message)}</p>`;}
}
document.addEventListener('DOMContentLoaded',()=>{
 ['jobs-scope','jobs-state'].forEach(id=>$(id).addEventListener('change',()=>loadJobs(true)));
 $('jobs-refresh').addEventListener('click',()=>loadJobs(true));
 let timer;$('jobs-q').addEventListener('input',()=>{clearTimeout(timer);timer=setTimeout(()=>loadJobs(true),300)});
 $('jobs-prev').addEventListener('click',()=>{if(jobsPage>0)jobsPage--;loadJobs()});
 $('jobs-next').addEventListener('click',()=>{jobsPage++;loadJobs()});
});
