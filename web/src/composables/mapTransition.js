// Only the map links establish a parent/child relationship between these tabs.
let finishMap
const expandCurve = 'cubic-bezier(.29,.08,.19,1)'
const collapseCurve = 'cubic-bezier(.81,0,.71,.92)'

export function mapMotion(to, from) {
  const back = from.name === 'lineups' && to.name === 'home' && history.state?.forward === from.fullPath
  const forward = from.name === 'home' && to.name === 'lineups' && history.state?.fromHomeMap
  if ((!forward && !back) || !Element.prototype.animate || matchMedia('(prefers-reduced-motion: reduce)').matches) {
    finishMap?.()
    return
  }

  // If history reverses mid-flight, hold the existing title until the other
  // page has restored its scroll, then continue from the actual on-screen box.
  const interrupted = finishMap?.(true)
  let destination
  return {
    css: false,
    onBeforeEnter(page) {
      destination = page
      page.classList.add('map-arrival')
    },
    onLeave(page, done) {
      const source = titleOf(page)
      const ready = to.name + '-ready'
      page.style.top = page.getBoundingClientRect().top + 'px'
      page.classList.add('map-departure')
      page.inert = true
      let frame, target
      const effects = []
      const list = () => (back ? page : destination)
      let title = interrupted
      if (title && source) source.style.visibility = 'hidden'
      const timer = setTimeout(() => play(false), 420)

      function finish(keepTitle) {
        if (finishMap !== finish) return
        finishMap = null
        clearTimeout(timer)
        cancelAnimationFrame(frame)
        window.removeEventListener(ready, restored)
        window.removeEventListener('resize', finish)
        window.removeEventListener('scroll', finish)
        if (keepTitle === true) title?.getAnimations().forEach((animation) => animation.pause())
        else title?.remove()
        if (target) target.style.visibility = ''
        destination?.classList.remove('map-arrival')
        list()?.classList.remove('map-surface')
        effects.forEach((animation) => animation.cancel())
        done()
        return title
      }

      function restored() {
        clearTimeout(timer)
        // Measure after Vue Router has restored this history entry's scroll.
        frame = requestAnimationFrame(() => play(true))
      }

      function play(loaded) {
        window.removeEventListener(ready, restored)
        const held = title?.getBoundingClientRect()
        title?.remove()
        title = null
        const compact = matchMedia('(max-width: 700px)').matches
        const duration = (compact ? 460 : 560) - (back ? 80 : 0)
        if (loaded && destination && source && (!back || page.querySelector('.crumb.back'))) {
          // The name must land on the final baseline, not halfway through a local entrance.
          destination.querySelectorAll('.head, .atlas, .caption h2 span').forEach((node) =>
            node.getAnimations().forEach((animation) => animation.finish())
          )
          target = titleOf(destination)
          if (target && target.textContent === source.textContent) {
            const start = held || source.getBoundingClientRect()
            const end = target.getBoundingClientRect()
            if (visible(start) && visible(end)) {
              title = movingTitle(source, target, start, end, duration, held, back)
              source.style.visibility = target.style.visibility = 'hidden'
            }
            // Keep the rectangle even if scrolling put the list title off screen.
            expandMap(back ? destination : page, list(), compact, back, duration, effects)
          }
        }
        window.addEventListener('resize', finish)
        window.addEventListener('scroll', finish, { passive: true })
        if (!effects.length && destination) {
          effects.push(destination.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 180, fill: 'both' }))
          effects.push(page.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 140, fill: 'both' }))
        }
        destination?.classList.remove('map-arrival')
        if (effects.length) effects[0].finished.then(finish, finish)
        else finish()
      }

      finishMap = finish
      window.addEventListener(ready, restored, { once: true })
    }
  }
}

// The list is already laid out at its final width. Only its window grows,
// so columns never reflow and the map underneath keeps its proportions.
function expandMap(home, list, compact, back, duration, effects) {
  const stage = home.querySelector(compact ? '.map.current' : '.stage')
  const from = stage?.getBoundingClientRect()
  const box = list.getBoundingClientRect()
  if (!from || !visible(from) || !box.width) return
  const top = Math.max(box.top, parseFloat(getComputedStyle(list).getPropertyValue('--rail')) || 0)
  const height = Math.min(box.bottom, innerHeight) - top
  if (height <= 0) return
  // Each interval is specified on the outward trip. Mirror the order on return.
  function move(node, first, last, begin = 0, end = 1, easing = expandCurve) {
    if (!node) return
    effects.push(
      node.animate([first, last], {
        duration: duration * (end - begin),
        delay: duration * (back ? 1 - end : begin),
        direction: back ? 'reverse' : 'normal',
        easing,
        fill: 'both'
      })
    )
  }

  list.classList.add('map-surface')
  const inset = [from.top - box.top, box.right - from.right, box.bottom - from.bottom, from.left - box.left]
  move(
    list,
    { clipPath: `inset(${inset.join('px ')}px round 5px)` },
    { clipPath: `inset(${top - box.top}px 0px ${box.bottom - top - height}px 0px round 0px)` }
  )
  move(
    list,
    { opacity: 0, visibility: 'hidden' },
    { opacity: 1, visibility: 'visible' },
    0.18, 0.78, 'ease-in-out'
  )
  // Keep labels out of the moving edge until there is room for the whole rail.
  for (const node of list.querySelectorAll('.crumb, .head small, .sort, .toolbar, aside.rail')) {
    move(node, { opacity: 0 }, { opacity: 1 }, 0.61, 1, 'ease-out')
  }
  const shown = { opacity: 1, translate: '0 0' }
  move(list.querySelector('.content'), { opacity: 0, translate: '0 12px' }, shown, 0.33, 0.9)
  for (const node of home.querySelectorAll('.topline, .cards, footer')) {
    move(node, shown, { opacity: 0, translate: '0 8px' }, 0, 0.42, 'ease-in-out')
  }
  if (compact) {
    // Clear the neighbouring labels first, retaining the selected tile under the moving name.
    for (const node of home.querySelectorAll('.map:not(.current), .map.current span')) {
      move(node, { opacity: 1 }, { opacity: 0 }, 0, 0.24, 'ease-in-out')
    }
    const anchor = from.left + from.width / 2 < box.left + box.width / 2 ? 'left' : 'right'
    const transformOrigin = anchor + ' center'
    move(
      stage,
      { transformOrigin, scale: 1, opacity: 1 },
      { transformOrigin, scale: box.width / from.width, opacity: 0 },
      0.08, 0.62, 'ease-in-out'
    )
    return
  }

  move(home.querySelector('.index'), shown, { opacity: 0, translate: '-12px 0' }, 0, 0.42, 'ease-in-out')
  const scale = Math.max(box.width / from.width, height / from.height)
  const dx = box.left + box.width / 2 - (from.left + from.width / 2)
  const dy = top + height / 2 - (from.top + from.height / 2)
  const cropX = 50 * (1 - box.width / (from.width * scale))
  const cropY = 50 * (1 - height / (from.height * scale))
  move(
    stage,
    { transform: 'translate(0px,0px) scale(1)', clipPath: 'inset(0% 0%)' },
    { transform: `translate(${dx}px,${dy}px) scale(${scale})`, clipPath: `inset(${cropY}% ${cropX}%)` }
  )
  for (const node of stage.querySelectorAll('.counts, .primary, .steppers')) {
    move(node, shown, { opacity: 0, translate: '0 10px' }, 0, 0.29, 'ease-out')
  }
  move(
    stage.querySelector('.plot'),
    { ...shown, scale: 1 },
    { opacity: 0, translate: '5% -3%', scale: 0.78 },
    0.035, 0.54
  )
  move(stage.querySelector('.scenery'), { opacity: 1 }, { opacity: 0 }, 0.15, 0.62, 'ease-in-out')
}

function titleOf(page) {
  return (
    page.querySelector('.list-map-name') ||
    page.querySelector(matchMedia('(max-width: 700px)').matches ? '.map.current strong' : '.caption h2')
  )
}

function visible(rect) {
  return rect.width && rect.bottom > 0 && rect.top < innerHeight
}

function movingTitle(source, target, start, end, duration, interrupted, back) {
  // Keep a single copy above the two fading pages. Render at the larger size
  // so that the text stays sharp as it expands back into the home atlas.
  const style = getComputedStyle(start.width > end.width ? source : target)
  const title = document.createElement('span')
  title.setAttribute('aria-hidden', 'true')
  title.className = 'moving-map-name'
  title.textContent = source.textContent
  Object.assign(title.style, {
    fontFamily: style.fontFamily,
    fontSize: style.fontSize,
    fontWeight: style.fontWeight,
    letterSpacing: style.letterSpacing,
    color: style.color
  })
  document.body.append(title)
  const box = title.getBoundingClientRect()
  function pose(rect, node) {
    const height = node ? parseFloat(getComputedStyle(node).fontSize) : rect.height
    const y = rect.top + (rect.height - height) / 2
    return { transform: `translate(${rect.left}px,${y}px) scale(${rect.width / box.width},${height / box.height})` }
  }
  title.animate([pose(start, interrupted ? null : source), pose(end, target)], {
    duration,
    easing: back ? collapseCurve : expandCurve,
    fill: 'both'
  })
  return title
}
