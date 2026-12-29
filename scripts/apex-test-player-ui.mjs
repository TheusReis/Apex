// Run with node scripts/apex-test-player-ui.mjs on Windows (or set EDGE_PATH).
import { spawn } from 'node:child_process'
import { readFileSync, mkdtempSync, rmSync } from 'node:fs'
import { createServer } from 'node:http'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

async function simulate() {
  const events = []
  const checks = []
  const report = message => navigator.sendBeacon('/result', message)
  const check = (label, ok) => {
    if (!ok) throw new Error(label + ' ' + JSON.stringify(events.slice(-3)))
    checks.push(label)
  }
  const expect = (type, value) => {
    const last = events.at(-1)
    check(type, last?.type === type && last.value === value)
    events.length = 0
  }
  const wait = ms => new Promise(resolve => setTimeout(resolve, ms))
  try {
    window.webkit = { messageHandlers: { player: { postMessage: event => events.push(event) } } }
    playerControls({
      localeTag: 'pt-BR', tvLayout: true, reduceMotion: true, playStationHints: true,
      title: 'Piloto', durationMs: 600000, positionMs: 150000,
      audioTracks: [{id: 3, label: 'Português'}, {id: 8, label: 'Inglês'}],
      selectedSubtitleLanguageKey: 'pt',
      subtitleLanguageItems: [{key:'pt', label:'Português', count:1, isSelected:true}],
      subtitleOptionItems: [{id:'pt1', languageKey:'pt', index:3, title:'Português'}],
      chapters: [{startMs:0, title:'Início'}, {startMs:45000, title:'A volta'}],
      episodeItems: [{index:0, season:1, episode:1, title:'Piloto', isCurrent:true},
        {index:1, season:1, episode:2, title:'A chegada'}]
    })
    playerControls({showOpeningOverlay:true, openingTitle:'Eu, a Patroa e as Crianças', openingMessage:'Carregando…'})
    check('opening', !openingOverlay.hidden && openingTitle.textContent === 'Eu, a Patroa e as Crianças')
    playerControls({showOpeningOverlay:false})
    playerUpdate({duration:600, position:150, paused:false, audioTracks:state.audioTracks})
    check('pt-BR', document.documentElement.lang === 'pt-BR')
    check('PS', !root.classList.contains('xbox-hints'))
    playerControls({playStationHints: false})
    check('Xbox', root.classList.contains('xbox-hints'))
    openPlayerModal('audio')
    document.querySelectorAll('.audio-track-row')[1].click()
    expect('selectAudioTrack', 8)
    openPlayerModal('subtitles')
    await wait(200)
    check('rapid menu switch', activeModal === 'subtitles')
    document.querySelector('.subtitle-option-row').click()
    expect('selectBuiltInSubtitleTrack', 3)
    openPlayerModal('chapters')
    document.querySelectorAll('.chapter-row')[1].click()
    expect('selectChapter', 1)
    await wait(200)
    check('auto close', !activeModal)
    openPlayerModal('speed')
    const speed = [...speedOptionList.querySelectorAll('button')].find(b => parseFloat(b.textContent) === 1.5)
    speed.click()
    expect('setPlaybackSpeed', 1.5)
    closePlayerModal()
    openPlayerModal('speed')
    await wait(200)
    check('reopen', activeModal === 'speed')
    openPlayerModal('episodes')
    document.querySelector('[data-episode-index="1"]').click()
    expect('selectEpisode', 1)
    closePlayerModal()
    const frame = {duration:600, position:150, bufferedPosition:215, paused:false}
    playerUpdate(frame)
    nuvioTvPlaybackInput(10)
    expect('scrubFinish', 140000)
    playerUpdate({...frame, position:140, loading:true, paused:true})
    check('buffering', bufferingStatus.classList.contains('visible'))
    playerUpdate({...frame, position:140})
    check('resume', !bufferingStatus.classList.contains('visible') && state.isPlaying)
    playerControls({party:{synced:true}})
    nuvioTvPlaybackInput(10)
    nuvioTvPlaybackInput(10)
    await wait(900)
    check('one room seek', events.filter(e => e.type === 'scrubFinish').length === 1)
    expect('scrubFinish', 120000)
    playerControls({party:null})
    const end = {heading:'Próximo episódio', playLabel:'Assistir agora', countdownActive:true}
    playerControls({tvEndScreen:end})
    await wait(100)
    nuvioTvPlaybackInput(5)
    expect('cancelTvEndAutoplay', 0)
    nuvioTvPlaybackInput(4)
    expect('playNextEpisode', 0)
    playerControls({tvEndScreen:{...end, playLabel:'Voltar', waitingForHost:true, countdownActive:false}})
    nuvioTvPlaybackInput(4)
    expect('backFromTvEnd', 0)
    playerControls({tvEndScreen:null, playbackErrorMessage:'Falha na reprodução', controlsVisible:false})
    nuvioTvPlaybackInput(5)
    expect('back', 0)
    report('PASS ' + checks.join(', '))
  } catch (e) {
    report('FAIL ' + e.message + ' after ' + checks.join(', '))
  }
}

const tmp = mkdtempSync(join(tmpdir(), 'apex-player-'))
try {
  const ui = new URL('../composeApp/src/desktopMain/resources/player-ui/', import.meta.url)
  for (const size of ['640,360', '1920,1080']) {
    let resolve, reject
    const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
    const server = createServer((req, res) => {
      if (req.url === '/result' && req.method === 'POST') {
        let data = ''
        req.on('data', chunk => data += chunk)
        req.on('end', () => { res.end(); resolve(data) })
        return
      }
      const file = req.url.slice(1)
      if (!/^[a-z-]+\.(css|js|html)$/.test(file)) return res.writeHead(404).end()
      let data
      try { data = readFileSync(new URL(file, ui), 'utf8') }
      catch { return res.writeHead(404).end() }
      if (file === 'controls.html') data = data.replace('</body>', () => '<script>(' + simulate + ')()</script></body>')
      res.setHeader('Content-Type', 'text/' + (file.endsWith('.js') ? 'javascript' : file.split('.')[1]) + '; charset=utf-8')
      res.end(data)
    })
    await new Promise(done => server.listen(0, '127.0.0.1', done))
    const timer = setTimeout(() => reject(new Error('No player response')), 10000)
    try {
      const browser = spawn(process.env.EDGE_PATH || 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
        ['--headless', '--disable-gpu', '--no-first-run', '--disable-background-networking',
          '--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE 127.0.0.1', '--user-data-dir=' + join(tmp, size),
          '--window-size=' + size, '--virtual-time-budget=3000', '--dump-dom',
          'http://127.0.0.1:' + server.address().port + '/controls.html'],
        {timeout:10000, stdio:'ignore', windowsHide:true})
      browser.once('error', reject)
      browser.once('exit', code => { if (code) reject(new Error('Browser exited with code ' + code)) })
      const report = await promise
      if (!report.startsWith('PASS')) throw new Error(size + ' ' + report)
      console.log(size, report)
    } finally {
      clearTimeout(timer)
      server.close()
      server.closeAllConnections()
    }
  }
} finally {
  await new Promise(resolve => setTimeout(resolve, 600))
  rmSync(tmp, {recursive:true, force:true, maxRetries:10, retryDelay:100})
}
