import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { useMotionValue, useSpring, useTransform, useVelocity } from 'framer-motion'

const SPRING = { stiffness: 520, damping: 36, mass: 0.7 }
const PRESS_SPRING = { stiffness: 600, damping: 30 }
const LIFT = 1.08
const SLOP = 4
const STRETCH = 0.3
const SQUASH = 0.12

const clamp = (value, min, max) => Math.min(Math.max(value, min), max)

const tick = () => {
  if (navigator.userActivation?.hasBeenActive) navigator.vibrate?.(4)
}

export function useLiquid({ count, active, onSelect }) {
  const ref = useRef(null)
  const items = useRef([])
  const drag = useRef(null)
  const placed = useRef(false)
  const [hover, setHover] = useState(null)
  const x = useMotionValue(0)
  const width = useMotionValue(0)
  const press = useMotionValue(1)
  const springX = useSpring(x, SPRING)
  const springWidth = useSpring(width, SPRING)
  const springPress = useSpring(press, PRESS_SPRING)
  const velocity = useVelocity(springX)
  const scaleX = useTransform([velocity, springPress], ([v, p]) => p * (1 + Math.min(Math.abs(v) / 2600, STRETCH)))
  const scaleY = useTransform([velocity, springPress], ([v, p]) => p * (1 - Math.min(Math.abs(v) / 6000, SQUASH)))

  const measure = useCallback(() => {
    const nodes = ref.current ? [...ref.current.querySelectorAll('[data-liquid]')] : []
    items.current = nodes.map((node) => ({ left: node.offsetLeft, width: node.offsetWidth }))
  }, [])

  const place = useCallback(
    (index, instant) => {
      const item = items.current[index]
      if (!item) return
      if (instant) {
        x.jump(item.left)
        width.jump(item.width)
        springX.jump(item.left)
        springWidth.jump(item.width)
      } else {
        x.set(item.left)
        width.set(item.width)
      }
    },
    [x, width, springX, springWidth],
  )

  useLayoutEffect(() => {
    measure()
    place(active, !placed.current)
    if (active >= 0) placed.current = true
  }, [active, count, measure, place])

  useEffect(() => {
    const node = ref.current
    if (!node) return undefined
    const observer = new ResizeObserver(() => {
      measure()
      if (!drag.current) place(active, true)
    })
    observer.observe(node)
    return () => observer.disconnect()
  }, [active, measure, place])

  const pointAt = (clientX) => {
    const node = ref.current
    const box = node.getBoundingClientRect()
    const local = clientX - box.left - node.clientLeft + node.scrollLeft
    let index = 0
    items.current.forEach((item, i) => {
      if (local >= item.left) index = i
    })
    return { index, local }
  }

  const finish = (e, commit) => {
    const current = drag.current
    if (!current || current.id !== e.pointerId) return
    drag.current = null
    press.set(1)
    setHover(null)
    const index = commit ? pointAt(e.clientX).index : active
    place(index)
    if (commit && index !== active) onSelect(index)
  }

  const handlers = {
    onPointerDown(e) {
      if (e.pointerType === 'mouse' && e.button !== 0) return
      measure()
      if (items.current.length === 0) return
      const { index } = pointAt(e.clientX)
      drag.current = { id: e.pointerId, startX: e.clientX, moved: false, index }
      e.currentTarget.setPointerCapture?.(e.pointerId)
      press.set(LIFT)
      setHover(index)
      if (active < 0) place(index, true)
    },
    onPointerMove(e) {
      const current = drag.current
      if (!current || current.id !== e.pointerId) return
      if (!current.moved && Math.abs(e.clientX - current.startX) < SLOP) return
      current.moved = true
      const { index, local } = pointAt(e.clientX)
      const item = items.current[index]
      const first = items.current[0]
      const last = items.current[items.current.length - 1]
      x.set(clamp(local - item.width / 2, first.left, last.left + last.width - item.width))
      width.set(item.width)
      if (index !== current.index) {
        current.index = index
        setHover(index)
        tick()
      }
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

  return { ref, hover, pill: { x: springX, width: springWidth, scaleX, scaleY }, handlers }
}
