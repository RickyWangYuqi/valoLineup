import { ref, computed } from 'vue'

export function useWorkList(fetchPage) {
  const rows = ref([])
  const loading = ref(true)
  const error = ref('')
  const total = ref(0)
  const page = ref(1)
  const size = 20
  const pages = computed(() => Math.ceil(total.value / size))
  let serial = 0

  async function load(next = page.value) {
    const request = ++serial
    loading.value = true
    error.value = ''
    try {
      const data = await fetchPage({ page: next, size })
      if (serial !== request) return
      total.value = data.total || 0
      if (next > Math.max(1, pages.value)) return load(Math.max(1, pages.value))
      page.value = next
      rows.value = data.list || []
    } catch (err) {
      if (serial === request) error.value = err.message || '加载失败'
    } finally {
      if (serial === request) loading.value = false
    }
  }
  return { rows, loading, error, total, page, pages, load }
}
