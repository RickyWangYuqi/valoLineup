import { computed, onBeforeUnmount, ref } from 'vue'
import { storageUrl, uploadImage } from '@/api/live'
import { reportUploadRejection } from '@/api/client'

export const MAX_IMAGES = 10

export function useShotUploads() {
  const images = ref([])
  const uploading = ref(false)
  const warning = ref('')
  const ready = computed(
    () => !uploading.value && images.value.length > 0 && images.value.every((i) => i.objectKey)
  )
  let sequence = 0
  let disposed = false
  onBeforeUnmount(() => {
    disposed = true
  })

  async function send(rows) {
    if (uploading.value || !rows.length) return
    uploading.value = true
    try {
      for (const row of rows) {
        if (disposed) break
        row.error = ''
        row.pending = true
        try {
          const data = await uploadImage(row.file, 'shot')
          if (!data?.objectKey) throw new Error('未取得截图地址')
          row.objectKey = data.objectKey
          row.url = data.url || storageUrl(data.objectKey)
          row.file = null
        } catch (err) {
          row.error = err.message || '上传失败'
        } finally {
          row.pending = false
        }
      }
    } finally {
      uploading.value = false
    }
  }

  function addFiles(files) {
    if (uploading.value) return
    const start = images.value.length
    const errors = []
    const reasons = new Set()
    for (const file of files) {
      if (images.value.length >= MAX_IMAGES) {
        reasons.add('count')
        errors.push('最多 10 张，多出的文件未上传。')
        break
      }
      if (!/\.(png|jpe?g|webp)$/i.test(file.name) || (file.type && !/^image\/(png|jpeg|webp)$/i.test(file.type))) {
        errors.push(file.name + ' 格式不支持')
        reasons.add('format')
      } else if (!file.size || file.size > 5 * 1024 * 1024) {
        errors.push(file.name + (file.size ? ' 超过 5 MB' : ' 是空文件'))
        reasons.add(file.size ? 'size' : 'empty')
      } else {
        images.value.push({ id: ++sequence, name: file.name, file, error: '', pending: false })
      }
    }
    warning.value = errors.join('，')
    reasons.forEach(reportUploadRejection)
    return send(images.value.slice(start))
  }

  function move(from, to) {
    if (uploading.value || to < 0 || to >= images.value.length || to === from) return
    const [row] = images.value.splice(from, 1)
    images.value.splice(to, 0, row)
  }

  function removeImage(index) {
    if (!uploading.value) images.value.splice(index, 1)
    warning.value = ''
  }

  return { images, uploading, warning, ready, addFiles, retry: (row) => send([row]), move, removeImage }
}
