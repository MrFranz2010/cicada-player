/* Cicada Web Player — statico, gratis, in italiano */
(function(){
  'use strict';

  const $ = (s, r=document) => r.querySelector(s);
  const $$ = (s, r=document) => Array.from(r.querySelectorAll(s));

  const audio = $('#audio');
  const storeKey = 'cicada_web_session_v1';
  let restorePending = false;
  const libKey = 'cicada_web_library_v1';
  const plKey = 'cicada_web_playlists_v1';

  // ---------- State ----------
  const state = {
    library: [],            // [{id,title,artist,album,src,duration,demo}]
    playlists: [],          // [{id,name,trackIds:[]}]
    currentContext: 'library', // 'library' | 'playlist:<id>'
    queue: [],              // array of track ids
    currentIndex: -1,
    shuffle: false,
    repeat: 'off',          // off | all | one
    searchQuery: '',
    selectedPlaylist: null,
    volume: 0.8,
    position: 0,
  };

  // ---------- Helpers ----------
  function uid(){ return 't_' + Math.random().toString(36).slice(2,10) + Date.now().toString(36); }
  function today(){ return new Date().toISOString().slice(0,10); }
  function fmtTime(sec){ if(!isFinite(sec)) return '0:00'; const m=Math.floor(sec/60); const s=Math.floor(sec%60); return m+':'+(s<10?'0':'')+s; }
  function findTrack(id){ return state.library.find(t=>t.id===id); }
  function contextTracks(){
    if(state.currentContext==='library') return state.library.map(t=>t.id);
    const pid = state.currentContext.replace('playlist:','');
    const pl = state.playlists.find(p=>p.id===pid);
    return pl ? pl.trackIds.slice() : [];
  }
  function shuffleArray(arr){
    const a = arr.slice();
    for(let i=a.length-1;i>0;i--){ const j=Math.floor(Math.random()*(i+1)); [a[i],a[j]]=[a[j],a[i]]; }
    return a;
  }

  // ---------- Persistence ----------
  function loadLibrary(){
    try{
      const raw = localStorage.getItem(libKey);
      const arr = raw ? JSON.parse(raw) : null;
      if(Array.isArray(arr) && arr.length){
        // demo tracks keep src relative; user tracks may have no src
        state.library = arr;
      } else {
        seedDemos();
      }
    }catch(e){ seedDemos(); }
    // ensure demos present
    if(!state.library.some(t=>t.demo)){ seedDemos(); }
  }
  function seedDemos(){
    const demos = [
      {id:'demo1',title:'SoundHelix 1',artist:'SoundHelix',album:'Demo',src:'assets/demo1.mp3',demo:true},
      {id:'demo2',title:'SoundHelix 2',artist:'SoundHelix',album:'Demo',src:'assets/demo2.mp3',demo:true},
      {id:'demo3',title:'SoundHelix 3',artist:'SoundHelix',album:'Demo',src:'assets/demo3.mp3',demo:true},
    ];
    for(const d of demos){
      if(!state.library.some(t=>t.id===d.id)) state.library.push(d);
    }
    saveLibrary();
  }
  function saveLibrary(){
    try{ localStorage.setItem(libKey, JSON.stringify(state.library.map(t=>({id:t.id,title:t.title,artist:t.artist,album:t.album,src:t.src,demo:!!t.demo,duration:t.duration||0})))); }catch(e){}
  }
  function loadPlaylists(){
    try{
      const raw = localStorage.getItem(plKey);
      const arr = raw ? JSON.parse(raw) : [];
      state.playlists = Array.isArray(arr) ? arr : [];
    }catch(e){ state.playlists=[]; }
  }
  function savePlaylists(){
    try{ localStorage.setItem(plKey, JSON.stringify(state.playlists)); }catch(e){}
  }
  function saveSession(){
    const sess = {
      day: today(),
      currentContext: state.currentContext,
      queue: state.queue,
      currentIndex: state.currentIndex,
      shuffle: state.shuffle,
      repeat: state.repeat,
      volume: state.volume,
      position: audio.currentTime || 0,
      selectedPlaylist: state.selectedPlaylist,
    };
    try{ localStorage.setItem(storeKey, JSON.stringify(sess)); }catch(e){}
  }
  function loadSession(){
    try{
      const raw = localStorage.getItem(storeKey);
      if(!raw) return;
      const sess = JSON.parse(raw);
      if(!sess || sess.day !== today()) return; // new day -> fresh shuffle later
      if(sess.currentContext) state.currentContext = sess.currentContext;
      if(Array.isArray(sess.queue)) state.queue = sess.queue.filter(id=>state.library.some(t=>t.id===id));
      if(typeof sess.currentIndex === 'number') state.currentIndex = sess.currentIndex;
      if(typeof sess.shuffle === 'boolean') state.shuffle = sess.shuffle;
      if(['off','all','one'].includes(sess.repeat)) state.repeat = sess.repeat;
      if(typeof sess.volume === 'number') state.volume = sess.volume;
      if(typeof sess.position === 'number') state.position = sess.position;
      if(sess.selectedPlaylist) state.selectedPlaylist = sess.selectedPlaylist;
    }catch(e){}
  }

  // ---------- Queue building ----------
  function buildQueueForContext(shuffle, currentId){
    const base = contextTracks();
    if(!shuffle){
      return base.slice();
    }
    // shuffle: try restore persisted same-day queue
    // (already in state.queue if valid) — handled by caller; here generate fresh
    let q = shuffleArray(base);
    if(currentId && q.includes(currentId)){
      q = [currentId].concat(q.filter(x=>x!==currentId));
    }
    return q;
  }
  function ensureQueue(currentId){
    const base = contextTracks();
    // validate
    const valid = state.queue.length>0 && state.queue.every(id=>base.includes(id)) && state.queue.length===base.length;
    if(!valid){
      state.queue = buildQueueForContext(state.shuffle, currentId);
    }
    if(currentId && !state.queue.includes(currentId)){
      // add track to queue (edge)
      state.queue = buildQueueForContext(state.shuffle, currentId);
    }
  }

  // ---------- Playback ----------
  function playTrack(id, context){
    if(context && context !== state.currentContext){
      state.currentContext = context;
      state.queue = [];
    }
    ensureQueue(id);
    const idx = state.queue.indexOf(id);
    if(idx >= 0) state.currentIndex = idx;
    else { state.queue = [id]; state.currentIndex = 0; }
    const t = findTrack(id);
    if(!t){ return; }
    audio.src = t.src;
    audio.volume = state.volume;
    audio.play().catch(()=>{});
    updateUI();
    saveSession();
  }
  function playCurrent(){
    if(state.currentIndex<0 || state.currentIndex>=state.queue.length){
      // play first
      if(state.queue.length===0) ensureQueue(null);
      if(state.queue.length===0) return;
      state.currentIndex=0;
    }
    const id = state.queue[state.currentIndex];
    const t = findTrack(id);
    if(!t) return;
    audio.src = t.src;
    audio.volume = state.volume;
    audio.play().catch(()=>{});
    updateUI();
    saveSession();
  }
  function togglePlay(){
    if(audio.paused){
      if(!audio.src && state.queue.length>0){
        playCurrent();
      } else if(!audio.src){
        // nothing loaded; try first track of context
        const base = contextTracks();
        if(base.length){ playTrack(base[0]); }
      } else {
        audio.play().catch(()=>{});
      }
    } else {
      audio.pause();
    }
    updateUI();
  }
  function nextTrack(){
    if(state.queue.length===0){ ensureQueue(null); }
    if(state.queue.length===0) return;
    if(state.repeat==='one'){
      // replay current
      audio.currentTime=0; audio.play().catch(()=>{}); return;
    }
    let i = state.currentIndex + 1;
    if(i >= state.queue.length){
      if(state.repeat==='all'){ i=0; }
      else { audio.pause(); state.currentIndex = state.queue.length-1; updateUI(); saveSession(); return; }
    }
    state.currentIndex = i;
    playCurrent();
  }
  function prevTrack(){
    if(state.queue.length===0) return;
    if(audio.currentTime > 3){ audio.currentTime=0; return; }
    let i = state.currentIndex - 1;
    if(i < 0){
      if(state.repeat==='all') i = state.queue.length-1;
      else i = 0;
    }
    state.currentIndex = i;
    playCurrent();
  }

  // ---------- Shuffle / Repeat toggles ----------
  function toggleShuffle(){
    state.shuffle = !state.shuffle;
    // rebuild queue preserving current track
    const curId = (state.currentIndex>=0 && state.currentIndex<state.queue.length) ? state.queue[state.currentIndex] : null;
    const base = contextTracks();
    if(state.shuffle){
      let q = shuffleArray(base);
      if(curId && q.includes(curId)) q = [curId].concat(q.filter(x=>x!==curId));
      state.queue = q;
    } else {
      state.queue = base.slice();
      if(curId){ const i = state.queue.indexOf(curId); if(i>=0) state.currentIndex=i; }
    }
    if(state.currentIndex<0 && state.queue.length>0) state.currentIndex=0;
    // sync currentIndex to current track
    if(curId){ const i=state.queue.indexOf(curId); if(i>=0) state.currentIndex=i; }
    $('#btn-shuffle').classList.toggle('active-state', state.shuffle);
    $('#mini-shuffle').classList.toggle('active-state', state.shuffle);
    $('#btn-shuffle').setAttribute('aria-pressed', state.shuffle);
    $('#mini-shuffle').setAttribute('aria-pressed', state.shuffle);
    saveSession();
    updateUI();
  }
  function cycleRepeat(){
    const order = ['off','all','one'];
    state.repeat = order[(order.indexOf(state.repeat)+1)%order.length];
    $('#btn-repeat').textContent = state.repeat==='one' ? '🔂' : '↻';
    $('#mini-repeat').textContent = state.repeat==='one' ? '🔂' : '↻';
    $('#btn-repeat').classList.toggle('active-state', state.repeat!=='off');
    $('#mini-repeat').classList.toggle('active-state', state.repeat!=='off');
    saveSession();
    updateUI();
  }

  // ---------- Render ----------
  function filteredTracks(list){
    const q = state.searchQuery.trim().toLowerCase();
    if(!q) return list;
    return list.filter(t => (t.title+' '+t.artist+' '+(t.album||'')).toLowerCase().includes(q));
  }
  function renderTrackList(container, ids, currentId){
    container.innerHTML = '';
    const tracks = ids.map(findTrack).filter(Boolean);
    const shown = filteredTracks(tracks);
    for(const t of shown){
      const li = document.createElement('li');
      if(t.id === currentId) li.classList.add('playing');
      li.innerHTML = `<div class="track-info"><div class="track-title">${escapeHtml(t.title)}</div><div class="track-artist">${escapeHtml(t.artist||'')}</div></div><div class="track-dur">${fmtTime(t.duration||0)}</div>`;
      li.addEventListener('click', (e)=>{
        // if playlist view context
        playTrack(t.id, state.currentContext);
      });
      // add-to-playlist button when in playlist detail? handled separately
      container.appendChild(li);
    }
    if(shown.length===0){
      const li = document.createElement('li');
      li.textContent = 'Nessun brano.';
      li.style.color='var(--muted)';
      li.style.cursor='default';
      container.appendChild(li);
    }
  }
  function escapeHtml(s){ return String(s||'').replace(/[&<>"']/g, c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c])); }

  function renderLibrary(){
    const ids = state.library.map(t=>t.id);
    const cur = (state.currentIndex>=0 && state.currentIndex<state.queue.length) ? state.queue[state.currentIndex] : null;
    renderTrackList($('#track-list'), ids, cur);
    $('#lib-count').textContent = state.library.length;
  }
  function renderPlaylists(){
    const ul = $('#playlist-list');
    ul.innerHTML = '';
    for(const pl of state.playlists){
      const li = document.createElement('li');
      li.dataset.id = pl.id;
      if(state.selectedPlaylist===pl.id) li.classList.add('active');
      li.innerHTML = `<span>${escapeHtml(pl.name)}</span><span class="count">${pl.trackIds.length}</span>`;
      li.addEventListener('click', ()=>{ selectPlaylist(pl.id); });
      ul.appendChild(li);
    }
    if(state.playlists.length===0){
      const li = document.createElement('li'); li.textContent='Nessuna playlist.'; li.style.color='var(--muted)'; li.style.cursor='default'; ul.appendChild(li);
    }
  }
  function selectPlaylist(id){
    state.selectedPlaylist = id;
    const pl = state.playlists.find(p=>p.id===id);
    $('#playlist-title').textContent = pl ? pl.name : '';
    $('#playlist-detail').hidden = false;
    $('#playlist-list').parentElement.querySelector('.panel-head').style.display='none';
    // hide create row
    renderPlaylistTracks();
    renderPlaylists();
  }
  function backToPlaylists(){
    state.selectedPlaylist = null;
    $('#playlist-detail').hidden = true;
    const head = $('#playlist-list').parentElement.querySelector('.panel-head');
    if(head) head.style.display='';
    renderPlaylists();
  }
  function renderPlaylistTracks(){
    if(!state.selectedPlaylist) return;
    const pl = state.playlists.find(p=>p.id===state.selectedPlaylist);
    if(!pl) return;
    const cur = (state.currentIndex>=0 && state.currentIndex<state.queue.length) ? state.queue[state.currentIndex] : null;
    renderTrackList($('#playlist-tracks'), pl.trackIds, cur);
    // attach long-press? add remove buttons via context not needed
  }

  function updateUI(){
    const curId = (state.currentIndex>=0 && state.currentIndex<state.queue.length) ? state.queue[state.currentIndex] : null;
    const t = curId ? findTrack(curId) : null;
    $('#np-title').textContent = t ? t.title : 'Nessun brano in riproduzione';
    $('#np-artist').textContent = t ? (t.artist||'') : 'Carica file o scegli un brano';
    $('#np-meta').textContent = t ? (t.album||'') : '';
    $('#cover-label').textContent = t ? (t.title||'CICADA').slice(0,12).toUpperCase() : 'CICADA';
    $('#mini-title').textContent = t ? t.title : 'Nessun brano';
    $('#mini-artist').textContent = t ? (t.artist||'—') : '—';
    $('#btn-play').textContent = audio.paused ? '▶' : '⏸';
    $('#mini-play').textContent = audio.paused ? '▶' : '⏸';
    $('#btn-shuffle').classList.toggle('active-state', state.shuffle);
    $('#mini-shuffle').classList.toggle('active-state', state.shuffle);
    $('#btn-shuffle').setAttribute('aria-pressed', state.shuffle);
    $('#mini-shuffle').setAttribute('aria-pressed', state.shuffle);
    const repIcon = state.repeat==='one' ? '🔂' : '↻';
    $('#btn-repeat').textContent = repIcon;
    $('#mini-repeat').textContent = repIcon;
    $('#btn-repeat').classList.toggle('active-state', state.repeat!=='off');
    $('#mini-repeat').classList.toggle('active-state', state.repeat!=='off');
    $('#btn-repeat').setAttribute('aria-pressed', state.repeat!=='off');
    $('#mini-repeat').setAttribute('aria-pressed', state.repeat!=='off');
    $('#volume').value = state.volume;
    audio.volume = state.volume;
    // highlight playing in lists
    renderLibrary();
    if(state.selectedPlaylist) renderPlaylistTracks();
    // duration
    if(t && isFinite(audio.duration) && audio.duration>0){
      $('#time-dur').textContent = fmtTime(audio.duration);
    }
  }

  // ---------- Events ----------
  audio.addEventListener('timeupdate', ()=>{
    if(audio.duration){
      const v = (audio.currentTime/audio.duration)*1000;
      $('#seek').value = v;
      $('#mini-seek').value = v;
      $('#time-cur').textContent = fmtTime(audio.currentTime);
    }
  });
  audio.addEventListener('loadedmetadata', ()=>{
    $('#time-dur').textContent = fmtTime(audio.duration);
    const t = state.currentIndex>=0 ? findTrack(state.queue[state.currentIndex]) : null;
    if(t){ t.duration = audio.duration; saveLibrary(); }
    if(restorePending && state.position>0 && isFinite(audio.duration) && audio.duration>0){
      audio.currentTime = Math.min(state.position, audio.duration);
      restorePending = false;
    }
  });
  audio.addEventListener('ended', ()=>{ nextTrack(); });
  audio.addEventListener('play', ()=>{ updateUI(); });
  audio.addEventListener('pause', ()=>{ updateUI(); saveSession(); });

  $('#seek').addEventListener('input', (e)=>{
    if(audio.duration){ audio.currentTime = (e.target.value/1000)*audio.duration; }
  });
  $('#mini-seek').addEventListener('input', (e)=>{
    if(audio.duration){ audio.currentTime = (e.target.value/1000)*audio.duration; }
  });
  $('#volume').addEventListener('input', (e)=>{ state.volume = parseFloat(e.target.value); audio.volume=state.volume; saveSession(); });

  $('#btn-play').addEventListener('click', togglePlay);
  $('#mini-play').addEventListener('click', togglePlay);
  $('#btn-next').addEventListener('click', nextTrack);
  $('#mini-next').addEventListener('click', nextTrack);
  $('#btn-prev').addEventListener('click', prevTrack);
  $('#mini-prev').addEventListener('click', prevTrack);
  $('#btn-shuffle').addEventListener('click', toggleShuffle);
  $('#mini-shuffle').addEventListener('click', toggleShuffle);
  $('#btn-repeat').addEventListener('click', cycleRepeat);
  $('#mini-repeat').addEventListener('click', cycleRepeat);

  // tabs
  $$('.tab').forEach(btn=>{
    btn.addEventListener('click', ()=>{
      $$('.tab').forEach(b=>{b.classList.remove('active');b.setAttribute('aria-selected','false');});
      btn.classList.add('active'); btn.setAttribute('aria-selected','true');
      const tab = btn.dataset.tab;
      $('#panel-library').hidden = tab!=='library';
      $('#panel-playlists').hidden = tab!=='playlists';
    });
  });

  // search
  $('#search').addEventListener('input', (e)=>{
    state.searchQuery = e.target.value;
    renderLibrary();
    if(state.selectedPlaylist) renderPlaylistTracks();
  });

  // load files
  $('#btn-load').addEventListener('click', ()=> $('#file-input').click());
  $('#file-input').addEventListener('change', (e)=>{
    const files = Array.from(e.target.files||[]);
    for(const f of files){
      const id = uid();
      const url = URL.createObjectURL(f);
      state.library.push({id, title: f.name.replace(/\.[^.]+$/,''), artist:'Sconosciuto', album:'Locale', src:url, demo:false, duration:0});
    }
    saveLibrary();
    renderLibrary();
    e.target.value='';
  });

  // playlists
  $('#btn-new-playlist').addEventListener('click', ()=>{
    $('#playlist-create').hidden = false;
    $('#new-playlist-name').focus();
  });
  $('#btn-cancel-playlist').addEventListener('click', ()=>{ $('#playlist-create').hidden = true; });
  $('#btn-create-playlist').addEventListener('click', ()=>{
    const name = $('#new-playlist-name').value.trim();
    if(!name) return;
    state.playlists.push({id: uid(), name, trackIds:[]});
    savePlaylists();
    $('#new-playlist-name').value='';
    $('#playlist-create').hidden = true;
    renderPlaylists();
  });
  $('#btn-back-playlists').addEventListener('click', backToPlaylists);
  $('#btn-add-to-playlist').addEventListener('click', openAddModal);

  function openAddModal(){
    const pl = state.playlists.find(p=>p.id===state.selectedPlaylist);
    if(!pl) return;
    const ul = $('#modal-track-list');
    ul.innerHTML = '';
    for(const t of state.library){
      const li = document.createElement('li');
      const inPl = pl.trackIds.includes(t.id);
      li.innerHTML = `<div class="track-info"><div class="track-title">${escapeHtml(t.title)}</div><div class="track-artist">${escapeHtml(t.artist||'')}</div></div><div class="track-actions"><button class="btn small ${inPl?'':'primary'}" type="button">${inPl?'Rimuovi':'Aggiungi'}</button></div>`;
      li.querySelector('button').addEventListener('click', (ev)=>{
        ev.stopPropagation();
        if(inPl){ pl.trackIds = pl.trackIds.filter(x=>x!==t.id); }
        else { pl.trackIds.push(t.id); }
        savePlaylists();
        openAddModal();
        renderPlaylistTracks();
      });
      ul.appendChild(li);
    }
    $('#modal-add').hidden = false;
  }
  $('#modal-close').addEventListener('click', ()=>{ $('#modal-add').hidden = true; });

  // play / shuffle playlist buttons
  $('#btn-play-playlist').addEventListener('click', ()=>{
    if(!state.selectedPlaylist) return;
    state.currentContext = 'playlist:'+state.selectedPlaylist;
    state.queue = [];
    const pl = state.playlists.find(p=>p.id===state.selectedPlaylist);
    if(!pl || pl.trackIds.length===0) return;
    if(state.shuffle){
      state.queue = shuffleArray(pl.trackIds);
    } else {
      state.queue = pl.trackIds.slice();
    }
    state.currentIndex = 0;
    playCurrent();
  });
  $('#btn-shuffle-playlist').addEventListener('click', ()=>{
    if(!state.selectedPlaylist) return;
    const pl = state.playlists.find(p=>p.id===state.selectedPlaylist);
    if(!pl || pl.trackIds.length===0) return;
    state.currentContext = 'playlist:'+state.selectedPlaylist;
    state.shuffle = true;
    state.queue = shuffleArray(pl.trackIds);
    state.currentIndex = 0;
    $('#btn-shuffle').classList.add('active-state');
    $('#mini-shuffle').classList.add('active-state');
    playCurrent();
  });

  // shuffle entire playlist shortcut: button in sidebar? Add "Mescola playlist" toggle already via global shuffle.
  // When shuffle toggled while playlist selected, context stays playlist.

  // keyboard
  document.addEventListener('keydown', (e)=>{
    const tag = (e.target && e.target.tagName) ? e.target.tagName.toLowerCase() : '';
    if(tag==='input' || tag==='textarea') {
      if(e.key==='Escape'){ e.target.blur(); }
      return;
    }
    // avoid Space/Enter activating a focused button
    if(e.target && e.target.tagName && e.target.tagName.toLowerCase()==='button'){
      try{ e.target.blur(); }catch(err){}
    }
    if(e.code==='Space'){ e.preventDefault(); togglePlay(); }
    else if(e.key==='ArrowLeft'){ e.preventDefault(); prevTrack(); }
    else if(e.key==='ArrowRight'){ e.preventDefault(); nextTrack(); }
    else if(e.key==='ArrowUp'){ e.preventDefault(); state.volume=Math.min(1,state.volume+0.05); audio.volume=state.volume; $('#volume').value=state.volume; saveSession(); updateUI(); }
    else if(e.key==='ArrowDown'){ e.preventDefault(); state.volume=Math.max(0,state.volume-0.05); audio.volume=state.volume; $('#volume').value=state.volume; saveSession(); updateUI(); }
    else if(e.key.toLowerCase()==='s'){ toggleShuffle(); }
    else if(e.key.toLowerCase()==='r'){ cycleRepeat(); }
    else if(e.key==='/'){ e.preventDefault(); $('#search').focus(); }
  });

  // ---------- Init ----------
  loadLibrary();
  loadPlaylists();
  loadSession();

  // validate queue after load
  if(state.queue.length){
    const base = (state.currentContext==='library') ? state.library.map(t=>t.id) : (state.playlists.find(p=>p.id===state.currentContext.replace('playlist:',''))?.trackIds||[]);
    const valid = state.queue.every(id=>base.includes(id)) && state.queue.length===base.length;
    if(!valid){ state.queue=[]; state.currentIndex=-1; }
  }

  // apply volume
  audio.volume = state.volume;
  $('#volume').value = state.volume;

  // restore UI state
      $('#btn-shuffle').classList.toggle('active-state', state.shuffle);
    $('#mini-shuffle').classList.toggle('active-state', state.shuffle);
    $('#btn-shuffle').setAttribute('aria-pressed', state.shuffle);
    $('#mini-shuffle').setAttribute('aria-pressed', state.shuffle);
    const repIcon = state.repeat==='one' ? '🔂' : '↻';
  $('#btn-repeat').textContent = repIcon;
  $('#mini-repeat').textContent = repIcon;
  $('#btn-repeat').classList.toggle('active-state', state.repeat!=='off');
  $('#mini-repeat').classList.toggle('active-state', state.repeat!=='off');

  // if session had current track, load it (paused) so UI shows
  if(state.currentIndex>=0 && state.currentIndex<state.queue.length){
    const id = state.queue[state.currentIndex];
    const t = findTrack(id);
    if(t){ restorePending = state.position>0; audio.src = t.src; audio.load(); if(state.position>0) audio.currentTime = state.position; }
  }

  renderLibrary();
  renderPlaylists();
  updateUI();

  // persist periodically
  setInterval(saveSession, 5000);
  window.addEventListener('beforeunload', saveSession);
  window.addEventListener('pagehide', saveSession);
  document.addEventListener('visibilitychange', ()=>{ if(document.visibilityState==='hidden') saveSession(); });

})();
