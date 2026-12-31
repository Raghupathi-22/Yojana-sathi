let adminJobs=[];
const valOrNull=v=>v===''?null:v;
async function loadAdminJobs(){
 await guarded(async()=>{
  const selector=$('admin-job-state');const existing=selector.value;
  selector.innerHTML='<option value="">Central</option>'+(meta?.states||[]).map(s=>`<option value="${esc(s.code)}">${esc(s.name)}</option>`).join('');
  selector.value=existing;
  adminJobs=await call.get('/api/admin/jobs');
  $('admin-job-list').innerHTML=adminJobs.map(j=>`<article class="scheme"><strong>${esc(j.title)}</strong><p>${esc(j.organization)} · ${esc(j.stateCode||'Central')} · ${esc(j.status)}</p><button class="btn secondary" data-job-edit="${esc(j.id)}">Edit</button></article>`).join('')||'<p>No jobs created yet.</p>';
 });
}
function editJob(j){
 const form=$('job-form');
 for(const el of form.elements){
  if(!el.name)continue;
  if(el.type==='checkbox')el.checked=!!j[el.name];
  else el.value=j[el.name]??'';
 }
 form.scrollIntoView({behavior:'smooth',block:'start'});
}
async function loadOfficialUpdates(){
 await guarded(async()=>{
  const [updates,runs]=await Promise.all([call.get('/api/admin/official-updates'),call.get('/api/admin/official-sync')]);
  const get=(r,k)=>r[k]??r[k.toUpperCase()]??'';
  $('sync-history').innerHTML=runs.map(r=>`<p>${esc(get(r,'source_name'))} · ${esc(get(r,'result'))} · ${esc(get(r,'checked_at'))} · ${esc(get(r,'imported_count'))} imported · ${esc(get(r,'published_count'))} published · ${esc(get(r,'pending_count'))} pending</p>`).join('')||'<p>No runs recorded. Run sync now or wait for the daily schedule.</p>';
  $('update-list').innerHTML=updates.map(r=>`<article class="scheme"><span class="tag">${esc(get(r,'kind'))} · ${esc(get(r,'review_status'))}</span><h3>${esc(get(r,'title'))}</h3><p>${esc(get(r,'source_name'))}</p><a href="${esc(safeUrl(get(r,'official_url')))}" target="_blank" rel="noopener noreferrer">Open official source ↗</a>
  <div class="actions">${get(r,'kind')==='JOB'?`<button class="btn secondary" data-draft-job="${esc(get(r,'id'))}">Create job draft</button>`:''}
  <button class="btn secondary" data-review-id="${esc(get(r,'id'))}" data-review-status="REVIEWED">Mark reviewed</button><button class="btn danger" data-review-id="${esc(get(r,'id'))}" data-review-status="REJECTED">Reject</button></div></article>`).join('')||'<p>No discovered updates.</p>';
  $('update-list').onclick=async event=>{
   const draft=event.target.closest('[data-draft-job]');
   if(draft){const r=updates.find(x=>String(get(x,'id'))===draft.dataset.draftJob);showView('jobs');editJob({title:get(r,'title'),organization:get(r,'source_name'),stateCode:get(r,'state_code'),officialUrl:get(r,'official_url'),active:false});}
   const review=event.target.closest('[data-review-id]');
   if(review)await guarded(async()=>{await call.post('/api/admin/official-updates/'+review.dataset.reviewId+'/review',{status:review.dataset.reviewStatus});loadOfficialUpdates()});
  };
 });
}
document.addEventListener('DOMContentLoaded',()=>{
 $('job-form').addEventListener('submit',async e=>{
  e.preventDefault(); const f=e.currentTarget;
  const obj=Object.fromEntries(new FormData(f).entries());
  const id=obj.id;delete obj.id;
  for(const key of ['stateCode','district','jobCategory','employmentType','notificationNumber','qualification','ageRequirements','payScale','applicationFee','startDate','deadline','selectionProcess','details','applyUrl'])obj[key]=valOrNull(obj[key]||'');
  obj.vacancies=obj.vacancies===''?null:Number(obj.vacancies);
  obj.active=f.active.checked;
  try{await (id?call.put('/api/admin/jobs/'+id,obj):call.post('/api/admin/jobs',obj));f.reset();f.elements.namedItem('id').value='';notice('job-admin-message','Saved','info');loadAdminJobs()}catch(err){notice('job-admin-message',err.message)}
 });
 $('job-form').addEventListener('reset',()=>setTimeout(()=>{$('job-form').elements.namedItem('id').value=''},0));
 $('admin-job-list').addEventListener('click',e=>{const b=e.target.closest('[data-job-edit]');if(b){const j=adminJobs.find(x=>String(x.id)===b.dataset.jobEdit);if(j)editJob(j)}});
 $('sync-refresh').addEventListener('click',loadOfficialUpdates);
 $('sync-now').addEventListener('click',()=>guarded(async()=>{await call.post('/api/admin/official-sync',{});notice('sync-message','Sync requested. Refresh status in a minute.','info')}));
});
