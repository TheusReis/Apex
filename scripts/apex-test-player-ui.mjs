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
    const canClickExit = () => {
      const rect = tvExit.getBoundingClientRect()
      return rect.width >= 40 && rect.x < innerWidth * .1 && rect.y < innerHeight * .1 &&
        document.elementFromPoint(rect.x + rect.width / 2, rect.y + rect.height / 2) === tvExit
    }
    check('exit during opening', canClickExit())
    const arrow = getComputedStyle(tvExit.querySelector('path'))
    check('exit arrow', arrow.fill === 'none' && arrow.stroke !== 'none')
    playerControls({showOpeningOverlay:false})
    playerUpdate({duration:600, position:150, paused:false, audioTracks:state.audioTracks})
    check('pt-BR', document.documentElement.lang === 'pt-BR')
    const transport = actionBar.querySelector('.tv-transport')
    check('Apex layout', root.classList.contains('tv-layout') && transport?.children[1] === toggle &&
      transport.querySelector('use')?.getAttribute('href') === '#icon-replay10' &&
      actionBar.querySelector('.tv-left') && actionBar.querySelector('.tv-right'))
    const playRect = toggle.getBoundingClientRect()
    check('centered play', playRect.width > 0 && Math.abs(playRect.left + playRect.width / 2 - innerWidth / 2) < 2)
    state.volumeLevel = 1
    nuvioTvPlaybackInput(12)
    expect('volumeChange', 1.05)
    for (let i = 0; i < 25; i++) nuvioTvPlaybackInput(12)
    check('stick volume capped at 200', state.volumeLevel === 2 && Number(volumeSlider.value) === 200 &&
      events.filter(e => e.type === 'volumeChange').length === 19)
    events.length = 0
    nuvioTvPlaybackInput(13)
    expect('volumeChange', 1.95)
    for (let i = 0; i < 19; i++) nuvioTvPlaybackInput(13)
    check('stick returns to 100', state.volumeLevel === 1)
    events.length = 0
    playerControls({videoBrightness:0})
    nuvioTvPlaybackInput(14)
    expect('videoBrightness', -5)
    const shade = () => {
      const match = /^rgba\(0, 0, 0, ([\d.]+)\)$/.exec(getComputedStyle(document.body).backgroundColor)
      return match ? Number(match[1]) : NaN
    }
    check('neutral dimming', Math.abs(shade() - .065) < .005)
    for (let i = 0; i < 11; i++) nuvioTvPlaybackInput(14)
    check('night minimum', Math.abs(shade() - .65) < .005 && brightnessRange.valueAsNumber === -50)
    playerControls({videoBrightness:-50, controlsVisible:false})
    check('night remains with hidden controls', Math.abs(shade() - .65) < .005)
    brightnessReset.click()
    expect('videoBrightness', 0)
    check('neutral reset', !document.body.style.backgroundColor)
    playerControls({videoBrightness:0, controlsVisible:true})
    check('PS', !root.classList.contains('xbox-hints'))
    check('autoplay hidden for movies', tvAutoplay.hidden)
    playerControls({showEpisodes:true, seriesAutoplay:false, controlsVisible:true})
    const thumb = tvAutoplay.querySelector('span')
    const left = thumb.getBoundingClientRect().left
    check('series switch left', left > innerWidth / 2 && tvAutoplay.getAttribute('aria-checked') === 'false')
    tvAutoplay.click()
    expect('toggleSeriesAutoplay', 0)
    playerControls({seriesAutoplay:true})
    await wait(70)
    check('series switch right', thumb.getBoundingClientRect().left > left + 12 &&
      getComputedStyle(tvAutoplay.querySelector('.autoplay-off')).display === 'none')
    tvFocusPlayer(seek)
    nuvioTvPlaybackInput(2)
    check('pad to autoplay', document.activeElement === tvAutoplay)
    nuvioTvPlaybackInput(0)
    expect('toggleSeriesAutoplay', 0)
    nuvioTvPlaybackInput(3)
    check('pad returns to seek', document.activeElement === seek)
    playerControls({controllerCursorHidden:true, showEpisodes:false, seriesAutoplay:false})
    const moved = dx => document.dispatchEvent(new PointerEvent('pointermove', {pointerType:'mouse', movementX:dx}))
    moved(0)
    check('cursor stays hidden', getComputedStyle(tvExit).cursor === 'none')
    moved(5)
    check('mouse restores cursor', getComputedStyle(tvExit).cursor !== 'none')
    check('native pointer notification', events.some(e => e.type === 'pointerMotion'))
    events.length = 0
    playerControls({playStationHints: false})
    check('Xbox', root.classList.contains('xbox-hints'))
    playerControls({streamInfoSections: [{title:'Vídeo', items:[
      {label:'Codec', value:'HEVC'}, {label:'Resolução', value:'3840 × 2160'},
      {label:'Formato da fonte', value:'Dolby Vision P8 · 10 bit'},
      {label:'Decodificação', value:'D3D11VA'}]}]})
    openPlayerModal('streamInfo')
    await wait(200)
    check('source signal', streamInfoContent.textContent.includes('Dolby Vision P8 · 10 bit') &&
      streamInfoContent.textContent.includes('D3D11VA'))
    playerControls({streamInfoSections:[{title:'Vídeo', items:[
      {label:'Formato da fonte', value:'SDR · 8 bit'}, {label:'Filtros solicitados', value:'RTX VSR + RTX HDR'}]}]})
    await wait(120)
    check('filter change', streamInfoContent.textContent.includes('RTX VSR + RTX HDR') &&
      !streamInfoContent.textContent.includes('Dolby Vision') &&
      streamInfoContent.scrollWidth <= streamInfoContent.clientWidth + 1)
    closePlayerModal()
    openPlayerModal('audio')
    document.querySelectorAll('.audio-track-row')[1].click()
    expect('selectAudioTrack', 8)
    openPlayerModal('subtitles')
    await wait(200)
    check('rapid menu switch', activeModal === 'subtitles')
    document.querySelector('.subtitle-option-row').click()
    expect('selectBuiltInSubtitleTrack', 3)
    subtitleDelayMinus.click()
    expect('subtitleDelayDelta', -100)
    subtitleDelayPlus.dispatchEvent(new MouseEvent('click', {shiftKey:true}))
    expect('subtitleDelayDelta', 25)
    subtitleDelayMinus.dispatchEvent(new MouseEvent('click', {shiftKey:true}))
    expect('subtitleDelayDelta', -25)
    subtitleDelayReset.click()
    expect('subtitleDelayReset', 0)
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
    for (const [code, shiftKey, delta] of [['KeyG', false, -100], ['KeyH', false, 100],
      ['KeyG', true, -25], ['KeyH', true, 25]]) {
      document.dispatchEvent(new KeyboardEvent('keydown', {code, shiftKey, bubbles:true}))
      expect('subtitleDelayDelta', delta)
    }
    const frame = {duration:600, position:150, bufferedPosition:215, paused:false}
    playerUpdate(frame)
    nuvioTvPlaybackInput(10)
    expect('scrubFinish', 140000)
    playerUpdate({...frame, position:140, loading:true, paused:true})
    check('buffering', bufferingStatus.classList.contains('visible'))
    playerUpdate({...frame, position:140})
    check('resume', !bufferingStatus.classList.contains('visible') && state.isPlaying)
    playerControls({seekStepSeconds:15, controlsVisible:true, pointerPreviewEnabled:true})
    check('jump label', actionBar.querySelector('[aria-label="+15 s"] text')?.textContent === '15')
    nuvioTvPlaybackInput(11)
    expect('scrubFinish', 155000)
    nuvioTvPlaybackInput(18)
    nuvioTvPlaybackInput(20)
    check('trigger preview', sceneTarget === 140000)
    nuvioTvPlaybackInput(5)
    check('cancel preview', scenePreview.hidden && state.positionMs === 155000)
    events.length = 0
    const rail = seek.getBoundingClientRect()
    const hover = fraction => seek.dispatchEvent(new PointerEvent('pointermove', {
      pointerType:'mouse', clientX:rail.left + rail.width * fraction
    }))
    check('rail reachable', document.elementFromPoint(rail.left + rail.width / 2, rail.top + rail.height / 2) === seek)
    hover(.25)
    hover(.5)
    await wait(220)
    const requests = events.filter(e => e.type === 'seekPreviewFast')
    check('hover without seek', rail.width > 0 && requests.length === 1 &&
      !events.some(e => e.type.startsWith('scrub')) && state.positionMs === 155000)
    const target = requests[0].value
    nuvioScene(target, 1, 1, '/wAA', true)
    check('thumbnail', !sceneFrame.hidden && scenePreview.getBoundingClientRect().width > 0 &&
      Math.abs(target - 300000) < 2000)
    seek.dispatchEvent(new PointerEvent('pointerleave'))
    nuvioScene(target, 1, 1, '/wAA')
    check('late frame', scenePreview.hidden)
    seek.value = 400
    seek.dispatchEvent(new Event('input'))
    check('drag', sceneTarget === 240000)
    seek.dispatchEvent(new Event('change'))
    check('commit drag', scenePreview.hidden && events.filter(e => e.type === 'scrubFinish').length === 1)
    playerControls({holdToSpeedEnabled:true, holdToSpeedValue:2.5, playbackSpeedLabel:'1,5x'})
    const space = type => document.dispatchEvent(new KeyboardEvent(type, {code:'Space', bubbles:true}))
    events.length = 0
    space('keydown')
    await wait(300)
    space('keyup')
    check('restore speed', events.filter(e => e.type === 'setPlaybackSpeed').map(e => e.value).join() === '2.5,1.5')
    space('keydown')
    window.dispatchEvent(new Event('blur'))
    space('keyup')
    check('blur cancels tap', !events.some(e => e.type === 'setPlaybackStateQuiet'))
    events.length = 0
    playerUpdate({...frame, paused:true})
    space('keydown')
    await wait(300)
    playerUpdate(frame)
    playerUpdate({...frame, paused:true, loading:true})
    space('keyup')
    check('restore pause after buffering', events.filter(e => e.type === 'setPlaybackStateQuiet')
      .map(e => e.value).join() === '1,0')
    playerUpdate({...frame, paused:true})
    playerUpdate({...frame, position:140})
    playerControls({seekStepSeconds:10, party:{synced:true}})
    events.length = 0
    nuvioTvPlaybackInput(10)
    nuvioTvPlaybackInput(10)
    await wait(900)
    check('one room seek', events.filter(e => e.type === 'scrubFinish').length === 1)
    expect('scrubFinish', 120000)
    nuvioTvPlaybackInput(10)
    playerControls({searchingNextEpisode:true})
    await wait(400)
    check('discard previous episode seek', !events.some(e => e.type === 'scrubFinish'))
    playerControls({party:null, searchingNextEpisode:false})
    playerControls({seekStepSeconds:30})
    playerUpdate({...frame, position:595})
    nuvioTvPlaybackInput(11)
    expect('scrubFinish', 600000)
    playerControls({seekStepSeconds:5})
    playerUpdate({...frame, position:3})
    nuvioTvPlaybackInput(10)
    expect('scrubFinish', 0)
    const end = {heading:'Próximo episódio', playLabel:'Assistir agora', countdownActive:true}
    playerControls({tvEndScreen:end})
    await wait(100)
    nuvioTvPlaybackInput(5)
    expect('cancelTvEndAutoplay', 0)
    nuvioTvPlaybackInput(4)
    nuvioTvPlaybackInput(4)
    check('single transition', events.filter(e => e.type === 'playNextEpisode').length === 1)
    expect('playNextEpisode', 0)
    playerControls({tvEndScreen:{...end, playLabel:'Voltar', waitingForHost:true, countdownActive:false}})
    nuvioTvPlaybackInput(4)
    expect('backFromTvEnd', 0)
    playerControls({nextEpisodeExitLabel:'Sair',tvEndScreen:{...end, episode:'Você ainda está assistindo?',
      playLabel:'Continuar', backLabel:'Sair', status:'A reprodução vai parar em 60 s', countdownActive:false}})
    check('still watching', !tvEndBack.hidden && tvEndPlay.textContent.includes('Continuar') && tvEndBack.textContent === 'Sair')
    tvEndBack.click()
    expect('exitStillWatching', 0)
    playerControls({tvEndScreen:null, nextEpisodeExitLabel:'', playbackErrorMessage:'Falha na reprodução', controlsVisible:false})
    check('pad cursor hidden on error', root.classList.contains('cursor-hidden'))
    nuvioTvPlaybackInput(5)
    expect('back', 0)
    playerControls({playbackErrorMessage:'', controlsVisible:true, isEnded:false, isFullscreen:true})
    await wait(600)
    const escape = (repeat = false) => document.dispatchEvent(new KeyboardEvent('keydown',
      {key:'Escape', code:'Escape', repeat, bubbles:true, cancelable:true}))
    check('exit at top left', canClickExit() && tvExit.getAttribute('aria-label') === 'Sair do player')
    events.length = 0
    tvExit.click()
    tvExit.click()
    escape()
    check('single exit on multiple clicks', events.filter(e => e.type === 'back').length === 1)
    await wait(600)
    events.length = 0
    openPlayerModal('audio')
    check('exit hidden under menu', !canClickExit())
    escape()
    check('escape closes menu first', !activeModal && !events.some(e => e.type === 'back'))
    await wait(200)
    playerControls({controlsVisible:true})
    events.length = 0
    escape(true)
    check('held escape ignored', !events.some(e => e.type === 'back'))
    escape()
    expect('back', 0)
    await wait(600)
    playerControls({controlsVisible:true})
    nuvioTvPlaybackInput(5)
    check('controller hides controls first', !events.some(e => e.type === 'back') && !canClickExit())
    nuvioTvPlaybackInput(22)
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
          '--window-size=' + size, '--virtual-time-budget=6000', '--dump-dom',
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
