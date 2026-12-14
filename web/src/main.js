import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { useUserStore } from './stores/user'
import './styles/tokens.css'
import './styles/base.css'

const app = createApp(App)
const pinia = createPinia()

// Cached images share their card's entrance. Only soften images that arrive later.
app.directive('soft-load', {
  mounted(image) {
    if (image.complete || !image.animate || image.closest('.landing')) return
    const start = performance.now()
    image.addEventListener(
      'load',
      () => {
        if (
          !image.isConnected ||
          performance.now() - start < 140 ||
          matchMedia('(prefers-reduced-motion: reduce)').matches
        )
          return
        image.animate([{ opacity: 0 }, {}], { duration: 260, easing: 'ease-out' })
      },
      { once: true }
    )
  }
})

app.use(pinia)
app.use(router)
app.mount('#app')
