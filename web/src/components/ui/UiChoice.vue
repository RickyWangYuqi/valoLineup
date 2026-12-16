<script setup>
import { computed, nextTick, ref, watch } from 'vue'

const props = defineProps({
  id: { type: String, required: true },
  listId: { type: String, required: true },
  optionPrefix: String,
  label: { type: String, required: true },
  choices: { type: Array, required: true },
  editable: Boolean,
  placeholder: String,
  maxlength: Number
})
const value = defineModel({ type: String, required: true })
const optionId = (index) => (props.optionPrefix || props.id) + '-' + index
const input = ref(null)
const list = ref(null)
const expanded = ref(false)
const active = ref(-1)
const filtering = ref(false)
const above = ref(false)
const height = ref(200)

const maxHeight = computed(() => (props.editable ? 200 : 346))
const options = computed(() => {
  const text = value.value.trim().toLowerCase()
  return filtering.value && text
    ? props.choices.filter((option) => option.label.toLowerCase().includes(text))
    : props.choices
})
const open = computed(() => expanded.value && options.value.length > 0)
const selected = computed(() => options.value.findIndex((item) => item.value === value.value))

function positionMenu() {
  const rect = input.value.getBoundingClientRect()
  const viewport = window.visualViewport
  const top = viewport?.offsetTop || 0
  const bottom = top + (viewport?.height || innerHeight)
  const rail = parseFloat(getComputedStyle(input.value).getPropertyValue('--rail'))
  const body = input.value.closest('.modal__body')?.getBoundingClientRect()
  const before = rect.top - Math.max(top, body?.top ?? rail) - 10
  const limit = body ? Math.min(body.bottom, bottom) : bottom
  const after = limit - rect.bottom - (!body && matchMedia('(max-width: 900px)').matches ? 72 : 10)
  above.value = after < Math.min(maxHeight.value, options.value.length * 42 + 10) && before > after
  height.value = Math.max(48, Math.min(maxHeight.value, above.value ? before : after))
}

watch(open, (shown, _, cleanUp) => {
  if (!shown) return
  positionMenu()
  window.addEventListener('scroll', positionMenu, { capture: true, passive: true })
  window.addEventListener('resize', positionMenu)
  window.visualViewport?.addEventListener('resize', positionMenu)
  cleanUp(() => {
    window.removeEventListener('scroll', positionMenu, true)
    window.removeEventListener('resize', positionMenu)
    window.visualViewport?.removeEventListener('resize', positionMenu)
  })
})

// Scroll only the popup, never the filter rail or the document.
function revealOption() {
  const menu = list.value
  const item = menu?.children[active.value]
  if (!item) return
  const top = item.offsetTop - 4
  const bottom = item.offsetTop + item.offsetHeight + 4
  if (top < menu.scrollTop) menu.scrollTop = top
  else if (bottom > menu.scrollTop + menu.clientHeight) menu.scrollTop = bottom - menu.clientHeight
}
function show(filter = false) {
  filtering.value = filter
  expanded.value = true
  active.value = props.editable ? -1 : selected.value
  if (list.value) list.value.scrollTop = 0
  if (!props.editable) nextTick(revealOption)
}
function toggle() {
  if (open.value) expanded.value = false
  else {
    input.value.focus()
    show()
  }
}
function choose(item) {
  if (!item) return
  value.value = item.value
  input.value.focus({ preventScroll: true })
  expanded.value = false
}
function navigate(event) {
  if (event.isComposing) return
  if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    expanded.value = false
  } else if (!props.editable && event.key === 'F4') {
    event.preventDefault()
    toggle()
  } else if (!props.editable && (event.key === 'Enter' || event.key === ' ')) {
    event.preventDefault()
    if (!open.value) show()
    else if (active.value >= 0) choose(options.value[active.value])
  } else if (!props.editable && (event.key === 'Home' || event.key === 'End')) {
    event.preventDefault()
    if (!open.value) show()
    active.value = event.key === 'Home' ? 0 : options.value.length - 1
    nextTick(revealOption)
  } else if (event.key === 'Enter' && open.value && active.value >= 0) {
    event.preventDefault()
    choose(options.value[active.value])
  } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    if (!props.choices.length) return
    event.preventDefault()
    if (!open.value) show()
    const count = options.value.length
    const down = event.key === 'ArrowDown'
    const current = active.value < 0 ? selected.value : active.value
    active.value = current < 0 ? (down ? 0 : count - 1) : (current + (down ? 1 : -1) + count) % count
    nextTick(revealOption)
  }
}
</script>

<template>
  <div class="choice" :class="{ above, area: editable }">
    <input
      v-if="editable"
      :id="id"
      ref="input"
      v-model="value"
      class="inp"
      :maxlength="maxlength"
      :placeholder="placeholder"
      role="combobox"
      autocomplete="off"
      aria-autocomplete="list"
      :aria-controls="listId"
      :aria-expanded="open"
      :aria-activedescendant="open && active >= 0 ? optionId(active) : undefined"
      @focus="show()"
      @click="!open && show()"
      @input="show(true)"
      @blur="expanded = false"
      @keydown="navigate"
    />
    <select
      v-else
      ref="input"
      :id="id"
      class="inp"
      v-model="value"
      :aria-controls="listId"
      :aria-expanded="open"
      :aria-activedescendant="open && active >= 0 ? optionId(active) : undefined"
      @mousedown.prevent="input.focus({ preventScroll: true })"
      @click.prevent="toggle"
      @blur="expanded = false"
      @keydown="navigate"
    >
      <option v-if="placeholder" value="" disabled hidden>{{ placeholder }}</option>
      <option v-for="item in options" :key="item.value" :value="item.value">
        {{ item.label }}{{ item.count != null ? ' (' + item.count + ')' : '' }}
      </option>
    </select>
    <button
      v-if="editable && choices.length"
      type="button"
      tabindex="-1"
      class="choice__toggle area__toggle"
      :aria-label="(open ? '收起' : '展开') + label"
      :aria-controls="listId"
      :aria-expanded="open"
      @mousedown.prevent
      @click="toggle"
    >
      <svg viewBox="0 0 20 20" aria-hidden="true"><path d="m5 8 5 5 5-5" /></svg>
    </button>
    <span v-else-if="!editable" class="choice__toggle" :aria-expanded="open" aria-hidden="true">
      <svg viewBox="0 0 20 20"><path d="m5 8 5 5 5-5" /></svg>
    </span>
    <transition name="sites">
      <ul
        v-show="open"
        :id="listId"
        ref="list"
        role="listbox"
        :aria-label="label"
        :style="{ maxHeight: height + 'px' }"
        @mousedown.prevent
      >
        <li
          v-for="(item, i) in options"
          :id="optionId(i)"
          :key="item.value"
          role="option"
          :class="{ active: i === active }"
          :aria-selected="value === item.value"
          @pointermove="active = i"
          @click="choose(item)"
        >
          {{ item.label }}
          <small v-if="item.count != null">{{ item.count }}</small>
          <svg v-if="item.value === value" viewBox="0 0 20 20" aria-hidden="true"><path d="m4 10 4 4 8-9" /></svg>
        </li>
      </ul>
    </transition>
  </div>
</template>

<style scoped>
.choice {
  position: relative;
}
.inp {
  width: 100%;
  min-height: 44px;
  padding: 9px 38px 9px 12px;
  background: var(--panel);
  color: var(--hi);
  border: 1px solid var(--line-3);
  border-radius: var(--r-md);
  scroll-margin-block: calc(var(--rail) + 12px) 166px;
  transition:
    border-color var(--dur-1),
    background-color var(--dur-1);
}
.inp:focus {
  outline: 2px solid transparent;
  border-color: var(--att);
  background: var(--panel-2);
}
select.inp {
  appearance: none;
  cursor: pointer;
}
span.choice__toggle {
  pointer-events: none;
}
.choice__toggle {
  position: absolute;
  right: 0;
  top: 0;
  height: 100%;
  width: 38px;
  display: grid;
  place-items: center;
  color: var(--sub);
}
svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-linecap: round;
  stroke-linejoin: round;
  stroke-width: 1.7;
  transition:
    transform var(--dur-2) var(--ease),
    color var(--dur-1);
}
.choice__toggle[aria-expanded='true'] svg {
  transform: rotate(180deg);
  color: var(--att);
}
ul {
  position: absolute;
  z-index: 4;
  inset: calc(100% + 6px) 0 auto;
  margin: 0;
  padding: 4px;
  overflow-y: auto;
  overscroll-behavior: contain;
  background: var(--panel-2);
  border: 1px solid var(--line-3);
  border-radius: var(--r-lg);
  box-shadow: var(--shadow-2);
  transform-origin: top;
}
.above ul {
  inset-block: auto calc(100% + 6px);
  transform-origin: bottom;
}
li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding: 0 10px;
  min-height: 42px;
  border-radius: var(--r-md);
  cursor: pointer;
  font-weight: 500;
  color: var(--sub);
  transition:
    background-color var(--dur-1),
    color var(--dur-1);
}
small {
  margin-left: auto;
  font: 13px var(--mono);
}
li.active {
  color: var(--hi);
  background: var(--hover);
}
li[aria-selected='true'] {
  color: var(--att);
  background: var(--warm);
}
li[aria-selected='true'].active {
  box-shadow: inset 2px 0 var(--att);
}
.sites-enter-active,
.sites-leave-active {
  transition:
    opacity 140ms,
    transform 220ms var(--ease);
}
.sites-leave-active {
  transition-duration: 110ms;
  pointer-events: none;
}
.sites-enter-from,
.sites-leave-to {
  opacity: 0;
  transform: scaleY(0.92) translateY(-5px);
}
.above .sites-enter-from,
.above .sites-leave-to {
  transform: scaleY(0.92) translateY(5px);
}
</style>
