import { onUnmounted, ref, watch } from 'vue'

/**
 * 数字滚动：数值变化时从当前显示值缓动到目标值。
 * 用法：const shown = useCountUp(computed(() => stats.total))
 */
export function useCountUp(source, { duration = 720 } = {}) {
  const display = ref(Number(source.value) || 0)
  let raf = 0

  watch(
    () => Number(source.value) || 0,
    (to) => {
      const from = Number(display.value) || 0
      if (from === to) return
      const start = performance.now()
      cancelAnimationFrame(raf)
      if (matchMedia('(prefers-reduced-motion: reduce)').matches) {
        display.value = to
        return
      }
      const tick = (now) => {
        const p = Math.min(1, (now - start) / duration)
        const eased = 1 - Math.pow(1 - p, 3)
        display.value = Math.round(from + (to - from) * eased)
        if (p < 1) raf = requestAnimationFrame(tick)
      }
      raf = requestAnimationFrame(tick)
    }
  )

  onUnmounted(() => cancelAnimationFrame(raf))
  return display
}
