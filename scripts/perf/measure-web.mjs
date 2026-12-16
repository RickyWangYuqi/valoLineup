// Run from the repository with installed web dependencies. No traffic to the API.
import { readdir } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'
import { resolve } from 'node:path'
import { setTimeout as sleep } from 'node:timers/promises'
import { createServer } from '../../web/node_modules/vite/dist/node/index.js'

const root = fileURLToPath(new URL('../../web/', import.meta.url))
const key = process.argv[2]
if (!key || !/^[a-zA-Z0-9_-]+$/.test(key)) throw Error('Specify a cache name')
const vite = await createServer({
  root,
  cacheDir: resolve(root, '../runtime/logs/web-' + key),
  server: { host: '127.0.0.1', port: 15173, strictPort: true },
  logLevel: 'error'
})
try {
  await vite.listen()
  const check = async path => {
    const r = await fetch('http://127.0.0.1:15173' + path)
    const body = await r.text()
    if (!r.ok || !body.includes(path === '/' ? '/src/main.js' : 'import')) {
      throw Error('Module load failed: ' + path)
    }
  }
  await check('/')
  await check('/src/main.js')
  const readyMs = performance.now()
  const peakReadyKiB = process.resourceUsage().maxRSS
  const views = (await readdir(resolve(root, 'src/views'), { recursive: true }))
    .filter(f => f.endsWith('.vue'))
  for (const file of views) await check('/src/views/' + file.replaceAll('\\', '/'))
  await sleep(10000)
  console.log(JSON.stringify({ readyMs, peakReadyKiB, views: views.length,
    afterViews: process.memoryUsage(), peakKiB: process.resourceUsage().maxRSS }))
} finally {
  await vite.close()
}
