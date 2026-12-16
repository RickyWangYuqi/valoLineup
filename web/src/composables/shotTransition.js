import { mapMotion } from './mapTransition'

// Only a direct activation can carry a cover across the route change.
let origin
const reduced = () => matchMedia('(prefers-reduced-motion: reduce)').matches

export function rememberShot(event, id) {
  origin = null
  if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || reduced()) return
  const image = event.currentTarget.querySelector('.card__img')
  if (!image?.naturalWidth || !image.animate) return
  // The card clips its hover zoom. Measure the visible frame, not the enlarged image.
  const rect = image.parentElement.getBoundingClientRect()
  if (rect.width) {
    origin = {
      id: String(id),
      rect,
      src: image.currentSrc,
      zoom: image.getBoundingClientRect().width / rect.width,
      aspect: image.naturalWidth / image.naturalHeight,
      time: performance.now()
    }
  }
}

function hasShot(route) {
  return (
    !!origin &&
    route.name === 'lineup' &&
    origin.id === String(route.params.id) &&
    performance.now() - origin.time < 1400 &&
    !reduced()
  )
}

function freezeSource(page, route) {
  if (!hasShot(route)) return
  page.style.top = page.getBoundingClientRect().top + 'px'
  const cover = page.querySelector(`a[href="/lineups/${origin.id}"] .card__thumb`)
  if (cover) cover.style.visibility = 'hidden'
}

export function takeShot(route) {
  const shot = hasShot(route) ? origin : null
  origin = null
  return shot
}

const easing = 'cubic-bezier(.2,.8,.25,1)'
const toRect = (box, target) =>
  `translate(${target.x - box.x}px,${target.y - box.y}px) scale(${target.width / box.width})`

// The gallery contains the entire screenshot. The card fills its frame by
// cropping from the centre. Match the pixels inside the clip as well as its box.
function coverScale(box, aspect) {
  const ratio = (box.width / box.height) / aspect
  return Math.max(ratio, 1 / ratio)
}

export function enterShot(viewer, start) {
  if (!start || reduced()) return
  const box = viewer.getBoundingClientRect()
  if (!box.width) return
  const timing = { duration: 420, easing }
  const frame = viewer.querySelector('.frame img')
  if (frame && frame.src === start.src) {
    frame.animate([{ scale: coverScale(box, start.aspect) * start.zoom }, { scale: 1 }], timing)
  }
  viewer.animate(
    [
      { transformOrigin: 'top left', transform: toRect(box, start.rect) },
      { transformOrigin: 'top left', transform: 'none' }
    ],
    timing
  )

  detailLayers(viewer.closest('.detail'))
}

// Each layer leaves along its own entry path, in reverse order.
function detailLayers(page, leaving = false) {
  function layer(selector, delay, duration, offset = 'none') {
    page.querySelectorAll(selector).forEach((node) => {
      const hidden = { opacity: 0, translate: offset }
      if (leaving) {
        const { opacity, translate } = getComputedStyle(node)
        node.animate([{ opacity, translate }, hidden], {
          delay: Math.max(0, (265 - delay) * 0.25),
          duration: 130,
          easing: 'cubic-bezier(.4,0,.7,1)',
          fill: 'both'
        })
      } else {
        node.animate([hidden, { opacity: 1, translate: 'none' }], { delay, duration, easing, fill: 'backwards' })
      }
    })
  }
  layer('.crumb, .head', 90, 260, '0 9px')
  layer('.info', 210, 235, matchMedia('(max-width: 900px)').matches ? '0 10px' : '12px 0')
  layer('.gallery__thumbs', 225, 220, '0 10px')
  layer('.gallery__nav, .expand, .gallery__idx', 265, 170)
  if (leaving) layer('.related .sec__title, .related .card', 300, 340, '0 16px')
}

let finishReturn
export function pageMotion(to, from) {
  finishReturn?.()
  const map = mapMotion(to, from)
  if (map) return map
  if (hasShot(to)) return { name: 'flight', onBeforeLeave: (page) => freezeSource(page, to) }
  // Only a history return points forward to the detail we just left.
  if (
    from.name === 'lineup' &&
    history.state?.forward === from.fullPath &&
    ['home', 'lineups', 'collections', 'lineup'].includes(to.name) &&
    !reduced() &&
    Element.prototype.animate
  )
    return returnMotion(to.name, from.params.id)
  return { name: 'page', mode: 'out-in' }
}

function returnMotion(name, id) {
  let destination
  return {
    css: false,
    onBeforeEnter(page) {
      destination = page
      page.classList.add('landing')
    },
    onLeave(page, done) {
      const viewer = page.querySelector('.gallery > .gallery__main')
      page.style.top = page.getBoundingClientRect().top + 'px'
      page.classList.add('returning-detail')
      page.inert = true
      const ready = name + '-ready'
      let frame, thumb, reveal
      function finish() {
        if (finishReturn !== finish) return
        finishReturn = null
        clearTimeout(timeout)
        cancelAnimationFrame(frame)
        window.removeEventListener(ready, restored)
        if (thumb?.style.visibility === 'hidden') {
          thumb.style.visibility = ''
          thumb.querySelectorAll('span').forEach((badge) => {
            badge.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 130, easing: 'ease-out' })
          })
        }
        destination?.classList.remove('landing')
        reveal?.cancel()
        done()
      }
      finishReturn = finish
      function fade() {
        window.removeEventListener(ready, restored)
        reveal = destination?.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 180, fill: 'both' })
        page.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 180 }).finished.then(finish, finish)
      }
      function restored() {
        clearTimeout(timeout)
        // The router restores scroll after the ready event, before the next paint.
        frame = requestAnimationFrame(() => {
          const start = viewer?.getBoundingClientRect()
          if (!destination || !start?.width || start.bottom <= 0 || start.top >= innerHeight || reduced())
            return fade()
          const link = destination.querySelector(`a[href="/lineups/${CSS.escape(String(id))}"]`)
          const image = link?.querySelector('.card__img')
          if (!image || (image.complete && !image.naturalWidth)) return fade()
          // Finish any list entrance before measuring the real, possibly reflowed cell.
          link.closest('.cell, .content-in')?.getAnimations().forEach((animation) => animation.finish())
          thumb = image.closest('.card__thumb')
          const end = thumb?.getBoundingClientRect()
          if (!end?.width || end.bottom <= 0 || end.top >= innerHeight) return fade()
          thumb.style.visibility = 'hidden'
          reveal = destination.animate([{ opacity: 0 }, { opacity: 1 }], {
            duration: 235,
            delay: 135,
            easing,
            fill: 'both'
          })
          landShot(viewer, image, start, end).finished.then(finish, finish)
        })
      }
      const timeout = setTimeout(fade, 440)
      window.addEventListener(ready, restored, { once: true })
      if (viewer) detailLayers(page, true)
    }
  }
}

function landShot(viewer, image, start, end) {
  viewer.getAnimations().forEach((animation) => animation.cancel())
  const box = viewer.getBoundingClientRect()
  const timing = { duration: 385, easing: 'cubic-bezier(.42,0,.17,1)', fill: 'both' }
  const frame = viewer.querySelector('.frame .slide:not(.incoming) img')
  if (frame?.naturalWidth) {
    // Pick up an interrupted entrance at its current crop, without resetting it.
    const scale = parseFloat(getComputedStyle(frame).scale) || 1
    frame.animate([{ scale }, { scale: coverScale(box, frame.naturalWidth / frame.naturalHeight) }], timing)
  }
  // A different gallery frame dissolves into the card's actual cover while shrinking.
  const src = image.currentSrc || image.src
  if (frame?.currentSrc !== src) {
    const cover = new Image()
    cover.className = 'return-cover'
    cover.alt = ''
    cover.src = src
    viewer.append(cover)
    cover.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 185, delay: 75, fill: 'both' })
  }
  viewer.style.transformOrigin = 'top left'
  return viewer.animate(
    [
      { transform: toRect(box, start), borderRadius: '0px' },
      { transform: toRect(box, end), borderRadius: (4 * box.width) / end.width + 'px' }
    ],
    timing
  )
}
