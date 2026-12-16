<script setup>
import { onBeforeUnmount, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { pageMotion } from '@/composables/shotTransition'
import AppTopBar from '@/components/AppTopBar.vue'
import MobileTabs from '@/components/MobileTabs.vue'
import UiToast from '@/components/ui/UiToast.vue'

const motion = shallowRef({ name: 'page', mode: 'out-in' })
const removeHook = useRouter().afterEach((to, from, failure) => {
  if (!failure) motion.value = pageMotion(to, from)
})
onBeforeUnmount(removeHook)
</script>

<template>
  <div class="app">
    <AppTopBar />
    <router-view v-slot="{ Component }">
      <transition v-bind="motion">
        <component :is="Component" :key="$route.meta.admin ? 'admin' : $route.name === 'lineup' ? $route.fullPath : $route.name" />
      </transition>
    </router-view>
    <MobileTabs />
    <UiToast />
  </div>
</template>

<style>
.app {
  min-height: 100%;
  padding-top: var(--rail);
  width: 100%;
  overflow-x: clip;
}

/* Hold the departing list at its scroll position behind the moving cover. */
.page.flight-leave-active {
  position: fixed;
  inset-inline: 0;
  pointer-events: none;
  transition: opacity 0.15s ease-out;
}
.flight-leave-to {
  opacity: 0;
}

.page.map-departure,
.page.returning-detail {
  position: fixed;
  inset-inline: 0;
  z-index: 3;
  pointer-events: none;
}
.page.map-arrival,
.page.landing {
  opacity: 0;
  pointer-events: none;
}
.page.map-surface {
  z-index: 4;
  background: var(--bg);
}
.moving-map-name {
  position: fixed;
  z-index: 5;
  pointer-events: none;
  white-space: nowrap;
  line-height: 1;
  left: 0;
  top: 0;
  transform-origin: left top;
}
.return-cover {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  pointer-events: none;
}

.page-enter-active {
  transition: opacity 0.2s var(--ease);
}
.page-leave-active {
  transition: opacity 0.14s var(--ease-in);
}
.page-enter-from,
.page-leave-to {
  opacity: 0;
}

@media (prefers-reduced-motion: no-preference) {
  /* Keep the page itself stationary. Each data block starts when it mounts. */
  .page:not(.detail) > .head,
  .home > .topline,
  .content-in {
    animation: content-arrive 360ms var(--ease) calc(min(var(--order, 0), 6) * 20ms) backwards;
  }
  .wait-in {
    animation: fade 160ms ease-out 120ms backwards;
  }
  @keyframes content-arrive {
    from {
      opacity: 0;
      translate: 0 10px;
    }
  }
}

@media (max-width: 900px) {
  .app {
    padding-bottom: 60px;
  }
}
</style>
