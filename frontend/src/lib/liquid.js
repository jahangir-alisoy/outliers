import { startTransition, useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'

const STIFFNESS = 125
const DAMPING = 17.5
const FOLLOW_FREQUENCY = 30
const FOLLOW_DAMPING = 0.85
const WIDTH_TIME = 0.06
const STRETCH = 0.12
const SQUASH = 0.05
const STRETCH_SPEED = 2400
const SETTLE_DISTANCE = 420
const EDGE = 0.4
const SLOP = 5
const SAMPLES = 60
const MAX_SPRING_SECONDS = 1.8
const MAX_START_VELOCITY = 14
const FALLBACK_EASING = 'cubic-bezier(0.22, 1, 0.36, 1)'
const FALLBACK_MS = 560
const REDUCED_MS = 200
const REST = 'scale(1, 1)'
const IDENTITY = 'matrix(1, 0, 0, 1, 0, 0)'

const clamp = (value, min, max) => Math.min(Math.max(value, min), max)
const linearEasing = typeof CSS !== 'undefined' && CSS.supports?.('transition-timing-function', 'linear(0, 1)')
const reducedMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches

function springTiming(startVelocity) {
  if (reducedMotion()) return { easing: FALLBACK_EASING, duration: REDUCED_MS }
  if (!linearEasing) return { easing: FALLBACK_EASING, duration: FALLBACK_MS }
  const dt = 1 / 240
  let position = 0
  let velocity = clamp(startVelocity, -MAX_START_VELOCITY, MAX_START_VELOCITY)
  let time = 0
  const values = [0]
  while (time < MAX_SPRING_SECONDS) {
    velocity += (STIFFNESS * (1 - position) - DAMPING * velocity) * dt
    position += velocity * dt
    time += dt
    values.push(position)
    if (Math.abs(1 - position) < 0.001 && Math.abs(velocity) < 0.02) break
  }
  values[values.length - 1] = 1
  const step = Math.max(1, Math.ceil(values.length / SAMPLES))
  const points = values.filter((_, i) => i % step === 0 || i === values.length - 1)
  return { easing: `linear(${points.map((p) => Number(p.toFixed(4))).join(', ')})`, duration: Math.round(time * 1000) }
}

const band = (distance, size) => (1 - 1 / ((distance * EDGE) / size + 1)) * size

const tick = () => {
  if (navigator.userActivation?.hasBeenActive) navigator.vibrate?.(3)
}

const stopStretch = (body) =>
  body.getAnimations().forEach((animation) => {
    if (animation.effect?.getKeyframes().some((keyframe) => keyframe.transform)) animation.cancel()
  })

export function useLiquid({ count, active, onSelect }) {
  const ref = useRef(null)
  const lensRef = useRef(null)
  const state = useRef({ x: 0, width: 0, items: [], drag: null, frame: 0, target: -1, placed: false })
  const [hover, setHover] = useState(null)
  const select = useRef(onSelect)
  select.current = onSelect

  const measure = useCallback(() => {
    const nodes = ref.current ? [...ref.current.querySelectorAll('[data-liquid]')] : []
    state.current.items = nodes.map((node) => ({ left: node.offsetLeft, width: node.offsetWidth }))
  }, [])

  const apply = useCallback((x, width) => {
    const lens = lensRef.current
    const s = state.current
    if (!lens) return
    lens.style.transform = `translate3d(${x}px, 0, 0)`
    if (Math.abs(width - s.width) > 0.1 || !lens.style.width) lens.style.width = `${width}px`
    s.x = x
    s.width = width
  }, [])

  const freeze = useCallback(() => {
    const lens = lensRef.current
    if (!lens) return
    const style = getComputedStyle(lens)
    const x = style.transform === 'none' ? 0 : new DOMMatrixReadOnly(style.transform).m41
    const width = parseFloat(style.width) || state.current.width
    lens.style.transition = 'none'
    apply(x, width)
  }, [apply])

  const holdBody = useCallback(() => {
    const body = lensRef.current?.firstElementChild
    if (!body) return
    const current = getComputedStyle(body).transform
    stopStretch(body)
    body.style.transform = current === 'none' ? REST : current
  }, [])

  const settle = useCallback((distance, duration) => {
    const body = lensRef.current?.firstElementChild
    if (!body) return
    const from = getComputedStyle(body).transform
    stopStretch(body)
    body.style.transform = REST
    if (reducedMotion()) return
    const stretch = Math.min(Math.abs(distance) / SETTLE_DISTANCE, 1) * STRETCH
    if (stretch < 0.005 && (from === 'none' || from === IDENTITY)) return
    body.animate(
      [
        { transform: from === 'none' ? REST : from },
        { transform: `scale(${1 + stretch}, ${1 - stretch * 0.45})`, offset: 0.3 },
        { transform: `scale(${1 - stretch * 0.18}, ${1 + stretch * 0.14})`, offset: 0.64 },
        { transform: REST },
      ],
      { duration: clamp(duration, 420, 820), easing: 'cubic-bezier(0.33, 1, 0.68, 1)' },
    )
  }, [])

  const glide = useCallback(
    (index, velocity = 0) => {
      const lens = lensRef.current
      const s = state.current
      const item = s.items[index]
      s.target = index
      if (!lens || !item) return
      const distance = item.left - s.x
      if (Math.abs(distance) < 0.5 && Math.abs(item.width - s.width) < 0.5) {
        lens.style.transition = 'none'
        apply(item.left, item.width)
        settle(0, REDUCED_MS)
        return
      }
      const { easing, duration } = springTiming(Math.abs(distance) > 1 ? velocity / distance : 0)
      lens.style.transition = `transform ${duration}ms ${easing}, width ${duration}ms ${easing}`
      apply(item.left, item.width)
      settle(distance, duration)
    },
    [apply, settle],
  )

  const place = useCallback(
    (index) => {
      const lens = lensRef.current
      const item = state.current.items[index]
      state.current.target = index
      if (!lens || !item) return
      lens.style.transition = 'none'
      apply(item.left, item.width)
    },
    [apply],
  )

  useLayoutEffect(() => {
    const s = state.current
    measure()
    if (s.drag || active < 0) return
    if (!s.placed) {
      place(active)
      s.placed = true
    } else if (s.target !== active) {
      glide(active)
    }
  }, [active, count, measure, place, glide])

  useEffect(() => {
    const node = ref.current
    if (!node) return undefined
    let size = `${node.offsetWidth}x${node.offsetHeight}`
    const observer = new ResizeObserver(() => {
      const next = `${node.offsetWidth}x${node.offsetHeight}`
      if (next === size) return
      size = next
      measure()
      const s = state.current
      if (!s.drag && s.target >= 0) place(s.target)
    })
    observer.observe(node)
    return () => observer.disconnect()
  }, [measure, place])

  useEffect(() => () => cancelAnimationFrame(state.current.frame), [])

  const local = (clientX) => {
    const node = ref.current
    const box = node.getBoundingClientRect()
    return clientX - box.left - node.clientLeft + node.scrollLeft
  }

  const indexAt = (x) => {
    let index = 0
    state.current.items.forEach((item, i) => {
      if (x >= item.left) index = i
    })
    return index
  }

  const aim = (x) => {
    const s = state.current
    const drag = s.drag
    const index = indexAt(x)
    const item = s.items[index]
    const first = s.items[0]
    const last = s.items[s.items.length - 1]
    const min = first.left
    const max = last.left + last.width - item.width
    const wanted = x - item.width / 2
    const size = item.width * 0.4
    drag.targetX = wanted < min ? min - band(min - wanted, size) : wanted > max ? max + band(wanted - max, size) : wanted
    drag.targetWidth = item.width
    if (index !== drag.index) {
      drag.index = index
      setHover(index)
      tick()
    }
  }

  const frame = (now) => {
    const s = state.current
    const drag = s.drag
    const body = lensRef.current?.firstElementChild
    if (!drag || !body) return
    const dt = clamp((now - drag.time) / 1000, 0.001, 0.034)
    drag.time = now
    const acceleration = FOLLOW_FREQUENCY ** 2 * (drag.targetX - s.x) - 2 * FOLLOW_DAMPING * FOLLOW_FREQUENCY * drag.velocity
    drag.velocity += acceleration * dt
    apply(s.x + drag.velocity * dt, s.width + (drag.targetWidth - s.width) * (1 - Math.exp(-dt / WIDTH_TIME)))
    const amount = reducedMotion() ? 0 : Math.min(Math.abs(drag.velocity) / STRETCH_SPEED, 1)
    body.style.transform = `scale(${1 + STRETCH * amount}, ${1 - SQUASH * amount})`
    s.frame = requestAnimationFrame(frame)
  }

  const finish = (e, commit) => {
    const s = state.current
    const drag = s.drag
    if (!drag || drag.id !== e.pointerId) return
    s.drag = null
    cancelAnimationFrame(s.frame)
    lensRef.current?.classList.remove('lifted')
    setHover(null)
    const index = commit ? indexAt(local(e.clientX)) : active
    if (index >= 0 && (drag.moved || index !== s.target)) glide(index, drag.velocity)
    if (commit && index !== active) {
      requestAnimationFrame(() => startTransition(() => select.current(index)))
    }
  }

  const handlers = {
    onPointerDown(e) {
      if (e.pointerType === 'mouse' && e.button !== 0) return
      measure()
      const s = state.current
      const lens = lensRef.current
      if (s.items.length === 0 || !lens) return
      freeze()
      holdBody()
      const index = indexAt(local(e.clientX))
      s.drag = { id: e.pointerId, startX: e.clientX, moved: false, index, targetX: s.x, targetWidth: s.width, velocity: 0, time: 0 }
      e.currentTarget.setPointerCapture?.(e.pointerId)
      lens.classList.add('lifted')
      setHover(index)
      if (!s.placed) {
        place(index)
        s.placed = true
      } else {
        glide(index)
      }
    },
    onPointerMove(e) {
      const s = state.current
      const drag = s.drag
      if (!drag || drag.id !== e.pointerId) return
      if (!drag.moved) {
        if (Math.abs(e.clientX - drag.startX) < SLOP) return
        drag.moved = true
        freeze()
        holdBody()
        drag.time = performance.now()
        s.frame = requestAnimationFrame(frame)
      }
      aim(local(e.clientX))
    },
    onPointerUp(e) {
      finish(e, true)
    },
    onPointerCancel(e) {
      finish(e, false)
    },
    onLostPointerCapture(e) {
      finish(e, false)
    },
  }

  return { ref, lensRef, hover, handlers }
}
