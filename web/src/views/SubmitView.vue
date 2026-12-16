<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { getMaps, getAgents, getAbilities, submitLineup } from '@/api/live'
import { loadMessage } from '@/composables/useCatalog'
import { MAX_IMAGES, useShotUploads } from '@/composables/useShotUploads'
import UiButton from '@/components/ui/UiButton.vue'
import UiIcon from '@/components/UiIcon.vue'
import ShotGallery from '@/components/ShotGallery.vue'
import UiChoice from '@/components/ui/UiChoice.vue'

const scenes = import.meta.glob('../assets/scenes/*.webp', { eager: true, import: 'default' })
const scene = (map) => scenes['../assets/scenes/' + map.nameCn + '.webp']
const maps = ref([])
const agents = ref([])
const abilities = ref([])
const loading = ref('')
const failure = ref('')
const choosingMap = ref(true)
const choosingAgent = ref(true)
const step = ref(0)
const direction = ref(0)
const busy = ref(false)
const done = ref(false)
const submissionId = ref(null)
const submitError = ref('')
const heading = ref(null)
const fields = ref(null)
const file = ref(null)
const dropping = ref(false)
const dragged = ref(-1)
const dragTarget = ref(-1)
const form = reactive({
  mapId: '',
  side: 'attack',
  agentId: '',
  abilityId: '',
  area: '',
  title: '',
  gameVersion: 'v12.09'
})
const { images, uploading, warning, ready, addFiles, retry, move, removeImage } = useShotUploads()
const steps = ['点位信息', '整理截图', '预览提交']
const activeAgent = computed(() => agents.value.find((a) => a.id === form.agentId))
const activeMap = computed(() => maps.value.find((m) => m.id === form.mapId))
const sites = computed(() => activeMap.value?.sites.map((value) => ({ value, label: value })) || [])
const activeAbility = computed(() => abilities.value.find((a) => a.id === form.abilityId))
const sideName = computed(() => (form.side === 'attack' ? '进攻' : '防守'))
const missing = computed(() => {
  if (!activeMap.value) return '选择地图'
  if (!activeAgent.value) return '选择英雄'
  if (!activeAbility.value) return '选择技能'
  if (!form.area.trim()) return '填写区域'
  if (!form.title.trim()) return '填写标题'
  if (!form.gameVersion.trim()) return '填写版本号'
  return ''
})
const canReview = computed(() => !missing.value && ready.value && !loading.value)
const hint = computed(() => {
  if (step.value === 0) return missing.value ? '请' + missing.value : ''
  if (uploading.value) return '正在上传截图…'
  if (!images.value.length) return '请至少添加一张截图'
  if (!ready.value) return '请重试或移除上传失败的截图'
  return ''
})
let request = 0
async function loadOptions(kind) {
  const version = ++request
  loading.value = kind
  failure.value = ''
  try {
    if (kind === '地图') {
      maps.value = await getMaps()
      if (!maps.value.length) failure.value = '暂无可选地图'
    } else if (kind === '英雄') {
      const rows = await getAgents(form.mapId)
      if (version !== request) return
      agents.value = rows
      if (!activeAgent.value) {
        form.agentId = form.abilityId = ''
        abilities.value = []
        choosingAgent.value = true
      }
      if (!rows.length) failure.value = '此地图暂无可选英雄，请更换地图。'
      else if (activeAgent.value && !abilities.value.length) return loadOptions('技能')
    } else {
      const rows = await getAbilities(form.agentId)
      if (version !== request) return
      abilities.value = rows
      if (!rows.length) failure.value = '此英雄暂无可选技能，请更换英雄。'
    }
  } catch (err) {
    if (version === request) failure.value = kind + loadMessage(err)
  } finally {
    if (version === request) loading.value = ''
  }
}
function focusSelection() {
  nextTick(() => {
    const section = fields.value
    if (section && section.getBoundingClientRect().top < 110) {
      section.scrollIntoView({ block: 'start' })
    }
  })
}
function selectMap(id) {
  focusSelection()
  choosingMap.value = false
  if (form.mapId === id && agents.value.length) return
  form.mapId = id
  agents.value = []
  loadOptions('英雄')
}
function selectAgent(id) {
  focusSelection()
  choosingAgent.value = false
  if (form.agentId === id && abilities.value.length) return
  form.agentId = id
  form.abilityId = ''
  abilities.value = []
  loadOptions('技能')
}
function retryOptions() {
  loadOptions(!maps.value.length ? '地图' : !agents.value.length ? '英雄' : '技能')
}
async function go(index) {
  if (busy.value || uploading.value || (index === 2 && !canReview.value)) return
  direction.value = index < step.value ? -1 : 1
  step.value = index
  submitError.value = ''
  dropping.value = false
  if (index === 0) {
    choosingMap.value = !activeMap.value
    choosingAgent.value = !activeAgent.value
  }
  await nextTick()
  window.scrollTo({ top: 0 })
  heading.value?.focus({ preventScroll: true })
}
function next() {
  if (canReview.value) go(2)
  else go(step.value === 0 ? 1 : 0)
}
function onFiles(event) {
  addFiles(event.target.files)
  event.target.value = ''
}
function startDrag(event, index) {
  dragged.value = index
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', String(index))
}
function dragOver(event) {
  if (dragged.value >= 0) {
    const tile = event.target.closest('.upl__item')
    dragTarget.value = tile ? Number(tile.dataset.index) : -1
  } else if (event.dataTransfer.types.includes('Files')) {
    dropping.value = true
  }
}
function resetDrag() {
  dropping.value = false
  dragged.value = dragTarget.value = -1
}
function onDrop(event) {
  if (dragged.value >= 0) move(dragged.value, dragTarget.value)
  else addFiles(event.dataTransfer.files)
  resetDrag()
}
function paste(event) {
  if (
    step.value !== 1 ||
    done.value ||
    !event.clipboardData?.files.length ||
    event.target.closest('input,textarea,[contenteditable]')
  )
    return
  event.preventDefault()
  addFiles(event.clipboardData.files)
}
async function submit() {
  if (busy.value || !canReview.value || step.value !== 2 || done.value) return
  busy.value = true
  submitError.value = ''
  try {
    const result = await submitLineup({
      mapId: form.mapId,
      agentId: form.agentId,
      abilityId: form.abilityId,
      side: form.side === 'attack' ? 1 : 2,
      area: form.area.trim(),
      title: form.title.trim(),
      gameVersion: form.gameVersion.trim(),
      mapName: activeMap.value.nameCn,
      agentName: activeAgent.value.nameCn,
      abilityName: activeAbility.value.nameCn,
      images: images.value.map(({ objectKey }) => ({ objectKey }))
    })
    submissionId.value = result?.submissionId
    done.value = true
    await nextTick()
    window.scrollTo({ top: 0 })
    heading.value?.focus({ preventScroll: true })
  } catch (err) {
    submitError.value = err.message || '提交失败，请稍后重试。'
  } finally {
    busy.value = false
  }
}
onMounted(() => {
  loadOptions('地图')
  window.addEventListener('paste', paste)
})
onBeforeUnmount(() => {
  ++request
  window.removeEventListener('paste', paste)
})
</script>

<template>
  <main class="page submit">
    <header v-if="!done" class="head">
      <h1 class="head__title" tabindex="-1" ref="heading">投稿点位</h1>
      <router-link to="/submissions">我的投稿 <UiIcon name="arrow" /></router-link>
    </header>
    <template v-if="!done">
      <nav class="stepper" aria-label="投稿步骤" :style="{ '--step': step }">
        <button
          v-for="(label, i) in steps"
          :key="label"
          class="st"
          :class="{ on: i === step }"
          :aria-current="i === step ? 'step' : undefined"
          :disabled="busy || uploading || (i === 2 && !canReview)"
          @click="go(i)"
        >
          <span>0{{ i + 1 }}</span
          >{{ label }}
        </button>
      </nav>
      <section :key="step" class="form" :class="{ changing: direction }" :style="{ '--dir': direction }">
        <template v-if="step === 0">
          <div class="grid" :class="{ picking: choosingMap }">
            <div class="fields" ref="fields">
              <div class="fld">
                <h2 v-if="choosingMap">选择地图</h2>
                <div v-if="choosingMap && maps.length" class="locations">
                  <button
                    v-for="(m, i) in maps"
                    :key="m.id"
                    class="o location content-in"
                    :style="{ '--order': i }"
                    :aria-pressed="form.mapId === m.id"
                    @click="selectMap(m.id)"
                  >
                    <img v-if="scene(m)" v-soft-load class="scene" :src="scene(m)" alt="" />
                    <img v-if="m.image" v-soft-load class="plan" :src="m.image" alt="" />
                    <strong>{{ m.nameCn }}</strong>
                  </button>
                </div>
                <button v-else-if="activeMap" class="chosen" @click="choosingMap = true">
                  <img v-if="activeMap.image" :src="activeMap.image" alt="" />{{ activeMap.nameCn }}
                  <span>更换地图</span>
                </button>
              </div>
              <template v-if="!choosingMap">
                <div class="fld row">
                  <h2>阵营</h2>
                  <div class="sides">
                    <button
                      v-for="side in ['attack', 'defense']"
                      :key="side"
                      :class="side"
                      :aria-pressed="form.side === side"
                      @click="form.side = side"
                    >
                      {{ side === 'attack' ? '进攻' : '防守' }}
                    </button>
                  </div>
                </div>
                <div class="fld" v-if="agents.length">
                  <template v-if="choosingAgent">
                    <h2>选择英雄</h2>
                    <div class="opts heroes">
                      <button
                        v-for="a in agents"
                        :key="a.id"
                        class="o"
                        :aria-pressed="a.id === form.agentId"
                        @click="selectAgent(a.id)"
                      >
                        <img v-if="a.avatarUrl" :src="a.avatarUrl" alt="" />{{ a.nameCn }}
                      </button>
                    </div>
                  </template>
                  <button v-else-if="activeAgent" class="chosen" @click="choosingAgent = true">
                    <img v-if="activeAgent.avatarUrl" :src="activeAgent.avatarUrl" alt="" />{{
                      activeAgent.nameCn
                    }}
                    <span>更换英雄</span>
                  </button>
                </div>
                <div class="fld" v-if="activeAgent && !choosingAgent && abilities.length">
                  <h2>选择技能</h2>
                  <div class="opts skills">
                    <button
                      v-for="ab in abilities"
                      :key="ab.id"
                      class="o"
                      :aria-pressed="form.abilityId === ab.id"
                      @click="form.abilityId = ab.id"
                    >
                      <img v-if="ab.iconUrl" :src="ab.iconUrl" alt="" /><b>{{ ab.keyBind }}</b
                      >{{ ab.nameCn }}
                    </button>
                  </div>
                </div>
                <template v-if="activeAbility && !choosingAgent">
                  <div class="fld fld--2">
                    <div>
                      <label for="area">区域</label>
                      <UiChoice
                        id="area"
                        list-id="sites"
                        option-prefix="site"
                        v-model="form.area"
                        editable
                        :choices="sites"
                        label="地图区域"
                        :maxlength="32"
                        placeholder="例如 A 大"
                      />
                    </div>
                    <div>
                      <label for="title">点位标题</label>
                      <input
                        id="title"
                        class="inp"
                        v-model="form.title"
                        maxlength="128"
                        placeholder="写清位置和用途，例如 A 大反清眼"
                      />
                    </div>
                  </div>
                  <div class="fld row">
                    <label for="version">游戏版本</label>
                    <input
                      id="version"
                      class="inp version"
                      v-model="form.gameVersion"
                      maxlength="16"
                      placeholder="版本号"
                    />
                    <span class="muted">与截图中的版本保持一致</span>
                  </div>
                </template>
              </template>
              <p class="status wait-in" v-if="loading" role="status">正在加载{{ loading }}…</p>
              <p v-else-if="failure" role="alert" class="status">
                {{ failure }} <UiButton @click="retryOptions">重试</UiButton>
              </p>
            </div>
            <aside v-if="!choosingMap && activeMap" class="summary">
              <div class="preview" :key="activeMap.id">
                <img v-if="images[0]?.url" class="cover" :src="images[0].url" alt="截图封面" />
                <template v-else>
                  <img class="scene" v-if="scene(activeMap)" :src="scene(activeMap)" alt="" />
                  <img class="plan" v-if="activeMap.image" :src="activeMap.image" alt="" />
                </template>
                <span class="side" :class="form.side">{{ sideName }}</span>
              </div>
              <h2>{{ form.title.trim() || activeMap.nameCn }}</h2>
              <p v-if="form.title || form.area">{{ activeMap.nameCn }} {{ form.area }}</p>
              <div v-if="activeAgent" class="agent" :key="activeAgent.id">
                <img v-if="activeAgent.avatarUrl" :src="activeAgent.avatarUrl" alt="" />{{ activeAgent.nameCn }}
                <b v-if="activeAbility">{{ activeAbility.keyBind }}</b
                >{{ activeAbility?.nameCn }}
              </div>
            </aside>
          </div>
        </template>

        <template v-else-if="step === 1">
          <div class="row upload-title">
            <h2>点位截图</h2>
            <span class="muted">{{ images.length }} / {{ MAX_IMAGES }}</span>
          </div>
          <p class="muted up__lead">第一张用作封面。可拖动截图或用箭头调整顺序。</p>
          <div
            class="upl"
            :class="{ dropping }"
            @dragover.prevent="dragOver"
            @dragleave.self="dropping = false"
            @drop.prevent="onDrop"
          >
            <input
              ref="file"
              :disabled="uploading"
              type="file"
              accept="image/png,image/jpeg,image/webp"
              multiple
              hidden
              @change="onFiles"
            />
            <TransitionGroup name="shot">
              <article
                v-for="(img, i) in images"
                :key="img.id"
                class="upl__item"
                :data-index="i"
                :class="{ target: dragTarget === i && dragged !== i }"
              >
                <div
                  class="shot"
                  :draggable="!!img.url && !uploading"
                  @dragstart="startDrag($event, i)"
                  @dragend="resetDrag"
                >
                  <img draggable="false" v-if="img.url" :src="img.url" :alt="img.name" />
                  <div v-else-if="img.error" class="retry">
                    <p role="alert">{{ img.error }}</p>
                    <UiButton size="sm" :disabled="uploading" @click="retry(img)">重试</UiButton>
                  </div>
                  <p v-else>{{ img.pending ? '上传中…' : '等待上传' }}</p>
                  <span>{{ i === 0 ? '封面' : i + 1 }}</span>
                </div>
                <div class="upl__act">
                  <button v-if="i > 0" class="upl__btn" :disabled="uploading" @click="move(i, 0)">设为封面</button>
                  <button
                    class="upl__btn"
                    :disabled="uploading || i === 0"
                    title="前移"
                    aria-label="前移"
                    @click="move(i, i - 1)"
                  >
                    <UiIcon name="prev" />
                  </button>
                  <button
                    class="upl__btn"
                    :disabled="uploading || i === images.length - 1"
                    title="后移"
                    aria-label="后移"
                    @click="move(i, i + 1)"
                  >
                    <UiIcon name="prev" class="flip" />
                  </button>
                  <button class="upl__btn upl__btn--rm" :disabled="uploading" @click="removeImage(i)">移除</button>
                </div>
              </article>
            </TransitionGroup>
            <button
              class="upl__add"
              :class="{ start: !images.length }"
              v-if="images.length < MAX_IMAGES"
              :disabled="uploading"
              @click="file.click()"
            >
              <svg viewBox="0 0 32 32" aria-hidden="true"><path d="M5 21v6h22v-6M16 22V4M8 12l8-8 8 8" /></svg>
              <strong>{{
                uploading ? '正在上传…' : images.length ? '添加截图' : '点击选择截图，或拖到这里'
              }}</strong>
              <span>可粘贴 JPG、PNG、WebP 图片，每张不超过 5 MB</span>
            </button>
          </div>
          <p v-if="warning" class="status" role="alert">{{ warning }}</p>
        </template>

        <div v-else class="review">
          <ShotGallery :images="images" :title="form.title" />
          <aside>
            <h2>{{ form.title.trim() }}</h2>
            <p>
              {{ activeMap.nameCn }} · {{ form.area.trim() }}
              <span class="review-side" :class="form.side">{{ sideName }}</span>
            </p>
            <div class="agent">
              <img v-if="activeAgent.avatarUrl" :src="activeAgent.avatarUrl" alt="" />{{ activeAgent.nameCn
              }}<b>{{ activeAbility.keyBind }}</b
              >{{ activeAbility.nameCn }}
            </div>
            <p>游戏版本 {{ form.gameVersion }}</p>
            <div class="edit">
              <button @click="go(0)" :disabled="busy">修改信息</button
              ><button @click="go(1)" :disabled="busy">调整截图</button>
            </div>
            <p class="muted">
              共 {{ images.length }} 张截图。通过审核后，点位将按此顺序发布并署名，你将获得 50 积分。
            </p>
          </aside>
        </div>
        <p v-if="submitError" class="status" role="alert">
          {{ submitError }} 请先在「我的投稿」中确认是否提交成功。
        </p>
        <footer
          class="form__foot"
          v-if="step !== 0 || !choosingMap"
          :class="{ sticky: step !== 0 || activeAbility }"
        >
          <UiButton v-if="step > 0" :disabled="busy || uploading" @click="go(step - 1)">上一步</UiButton>
          <span class="muted" role="status">{{ hint }}</span>
          <UiButton v-if="step < 2" variant="primary" :disabled="uploading || !!hint || !!loading" @click="next">
            {{ canReview ? '预览投稿' : step === 0 ? '整理截图' : '完善点位信息' }} <UiIcon name="arrow" />
          </UiButton>
          <UiButton v-else variant="primary" :loading="busy" :disabled="!canReview" @click="submit"
            >提交审核</UiButton
          >
        </footer>
      </section>
    </template>
    <section v-else class="done" aria-labelledby="submitted-title">
      <div class="done__heading">
        <svg viewBox="0 0 32 32" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="2">
          <circle cx="16" cy="16" r="14" />
          <path d="m9 16 5 5 9-10" pathLength="1" />
        </svg>
        <h1 id="submitted-title" ref="heading" tabindex="-1">已提交审核</h1>
      </div>
      <p class="done__hint">审核结果会显示在「我的投稿」中。</p>
      <div class="done__entry">
        <img v-if="images[0]?.url" :src="images[0].url" alt="" @error="$event.target.hidden = true" />
        <div>
          <h2>{{ form.title.trim() }}</h2>
          <p>{{ activeMap.nameCn }} · {{ sideName }} · {{ activeAgent.nameCn }} · {{ activeAbility.nameCn }}</p>
          <p v-if="submissionId != null">投稿编号 <span class="mono">{{ submissionId }}</span></p>
        </div>
      </div>
      <div class="done__actions">
        <UiButton variant="primary" to="/submissions">查看我的投稿 <UiIcon name="arrow" /></UiButton>
        <UiButton to="/lineups">回点位库</UiButton>
      </div>
    </section>
  </main>
</template>
<style scoped>
.done {
  max-width: 640px;
  margin: clamp(24px, 8vh, 96px) auto 0;
  color: var(--hi);
}
.done__heading, .done__actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.done__heading svg {
  width: 32px;
  color: var(--accent);
}
.done__heading h1 {
  font-size: clamp(25px, 3vw, 32px);
  outline: none;
}
.done__hint, .done__entry p {
  color: var(--sub);
  font-size: 14px;
  line-height: 1.65;
  margin-top: 6px;
}
.done__entry {
  display: flex;
  align-items: center;
  gap: 20px;
  margin: 24px 0;
  padding: 22px 0;
  border-block: 1px solid var(--line);
  overflow-wrap: anywhere;
}
.done__entry img {
  width: 32%;
  aspect-ratio: 16/9;
  object-fit: cover;
  border-radius: var(--r-md);
}
.done__entry h2 {
  font-size: 18px;
  line-height: 1.5;
}
.done__entry .mono {
  color: var(--hi);
}
.done__actions {
  flex-wrap: wrap;
}
.done__actions .btn {
  min-height: 44px;
}
@media (max-width: 520px) {
  .done__entry {
    flex-direction: column;
    align-items: stretch;
    gap: 14px;
  }
  .done__entry img {
    width: 100%;
  }
  .done__actions {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
  }
}
.head,
.stepper,
.st,
.row,
.chosen,
.o,
.agent,
.form__foot,
.edit,
.upl__act {
  display: flex;
  align-items: center;
  gap: 12px;
}
.head {
  justify-content: space-between;
  margin-bottom: 24px;
}
.head h1 {
  font-size: 31px;
  text-wrap: balance;
  outline: none;
}
.head a,
.muted,
.summary p,
.review p,
.chosen span,
.upl__act,
.upl__add span {
  color: var(--sub);
  font-size: 14px;
}
.head .icon,
.head a:hover,
.chosen span,
.edit button,
.upl__add svg {
  color: var(--att);
}
.stepper {
  position: relative;
  gap: 0;
  border-bottom: 1px solid var(--line);
  margin-bottom: 26px;
}
.stepper:after {
  content: '';
  position: absolute;
  bottom: -1px;
  height: 2px;
  width: calc(100% / 3);
  background: var(--accent);
  transform: translateX(calc(100% * var(--step)));
  transition: transform 0.32s var(--ease);
}
.st {
  flex: 1;
  justify-content: center;
  padding-bottom: 14px;
  color: var(--sub);
}
.st span {
  font: 14px var(--mono);
}
.st:disabled {
  cursor: default;
  color: var(--dim);
}
.st.on {
  color: var(--hi);
  font-weight: 700;
}
.st.on span {
  color: var(--att);
}
h2,
label,
.chosen {
  color: var(--hi);
  font-weight: 600;
  font-size: 16px;
}
.grid,
.review {
  display: grid;
  gap: clamp(28px, 4vw, 62px);
  grid-template-columns: minmax(0, 1.45fr) minmax(0, 1fr);
}
.fields {
  scroll-margin-top: calc(var(--rail) + 12px);
}
.grid.picking {
  grid-template-columns: minmax(0, 1fr);
}
.fields,
.summary,
.review > * {
  min-width: 0;
}
.locations,
.opts,
.upl,
.fld--2 {
  display: grid;
  gap: 12px;
}
.locations {
  grid-template-columns: repeat(5, minmax(0, 1fr));
  margin-top: 15px;
}
.o {
  border-radius: var(--r-md);
  text-align: left;
  color: var(--sub);
  font-size: 14px;
  gap: 8px;
  padding: 6px 8px;
  border: 1px solid var(--clear);
}
.o.location,
.preview,
.shot {
  position: relative;
  overflow: hidden;
  isolation: isolate;
  background: var(--panel);
  border-radius: var(--r-lg);
}
.o.location {
  aspect-ratio: 1.78;
  align-items: end;
  padding: 14px 16px;
  color: var(--hi);
}
.location strong {
  font-size: 17px;
  z-index: 1;
  text-shadow: 0 2px 6px var(--bg);
}
.scene,
.plan {
  position: absolute;
  object-fit: contain;
  pointer-events: none;
}
.scene {
  inset: 0;
  height: 100%;
  width: 100%;
  object-fit: cover;
  transform: scale(1.35);
  opacity: 0.55;
  filter: blur(2px);
}
.location:before,
.preview:before {
  position: absolute;
  content: '';
  inset: 0;
  background: linear-gradient(30deg, var(--shade) 6%, var(--clear) 78%);
  z-index: 1;
  pointer-events: none;
}
.plan {
  height: 105%;
  width: 71%;
  right: -1%;
  top: -3%;
  transform: rotate(-12deg);
  filter: drop-shadow(0 6px 0 var(--shadow));
}
.preview {
  aspect-ratio: 16/9;
}
.preview .plan {
  width: 100%;
  height: 88%;
  top: 5%;
  filter: drop-shadow(0 6px 0 var(--att));
  transform: perspective(740px) rotateX(23deg) rotateZ(-14deg);
}
.preview .cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.preview:has(.cover):before {
  display: none;
}
.side,
.shot span {
  position: absolute;
  z-index: 2;
  left: 12px;
  top: 12px;
  padding: 3px 9px;
  background: var(--shade);
  border-radius: var(--r);
  font-size: 14px;
  font-weight: 600;
}
.fld + .fld {
  margin-top: 20px;
}
.chosen,
.sides button {
  white-space: nowrap;
}
.chosen {
  width: 100%;
  border-bottom: 1px solid var(--line);
  padding: 0 0 14px;
}
.chosen span {
  margin-left: auto;
}
.chosen img,
.agent img {
  width: 38px;
  height: 38px;
  object-fit: contain;
}
.row {
  flex-wrap: wrap;
  gap: 14px;
}
.sides {
  display: flex;
  gap: 6px;
}
.sides button,
.skills .o {
  padding: 7px 20px;
  border: 1px solid var(--line-3);
  border-radius: var(--r-md);
}
.attack,
.shot span {
  color: var(--att);
}
.defense {
  color: var(--def);
}
.sides .attack[aria-pressed='true'],
.o[aria-pressed='true']:not(.location) {
  background: var(--warm);
  color: var(--att);
  border-color: currentColor;
}
.sides .defense[aria-pressed='true'] {
  background: var(--cool);
  border-color: currentColor;
}
.opts {
  gap: 4px;
  margin-top: 10px;
  grid-template-columns: repeat(auto-fit, minmax(116px, 1fr));
}
.opts img {
  width: 32px;
  height: 32px;
  object-fit: contain;
}
.skills {
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 8px;
}
.skills .o {
  padding: 8px;
  gap: 6px;
}
.skills img {
  width: 24px;
  height: 24px;
}
b {
  font: 600 14px var(--mono);
  border: 1px solid var(--edge);
  border-radius: var(--r);
  padding: 2px 4px;
}
.fld--2 {
  grid-template-columns: minmax(115px, 1fr) minmax(0, 2.6fr);
}
.fld--2 label {
  display: block;
  margin-bottom: 8px;
}
.inp {
  width: 100%;
  background: var(--panel);
  color: var(--hi);
  border: 1px solid var(--line-3);
  border-radius: var(--r-md);
  padding: 9px 12px;
  min-height: 44px;
  transition:
    border-color var(--dur-1),
    background-color var(--dur-1);
}
.inp:focus {
  outline: 2px solid transparent;
  border-color: var(--att);
  background: var(--panel-2);
}
.version {
  width: 132px;
}
.summary {
  align-self: start;
  position: sticky;
  top: calc(var(--rail) + 18px);
}
.summary h2,
.review h2 {
  font-size: 23px;
  overflow-wrap: anywhere;
}
.summary h2 {
  margin-top: 16px;
}
.summary p,
.review p {
  margin-top: 8px;
  overflow-wrap: anywhere;
}
.agent {
  gap: 9px;
  margin: 14px 0;
  color: var(--hi);
}
.agent img {
  border-radius: 50%;
  background: var(--hover);
}
.form__foot,
.edit {
  border-top: 1px solid var(--line);
  padding-top: 20px;
  margin-top: 26px;
}
.form__foot .muted {
  margin-left: auto;
  text-align: right;
}
.form__foot .btn--primary {
  min-width: 140px;
  min-height: 44px;
  gap: 14px;
}
.upload-title h2 {
  font-size: 22px;
}
.up__lead {
  margin: 6px 0 18px;
}
.upl {
  grid-template-columns: repeat(auto-fill, minmax(min(280px, 100%), 1fr));
  gap: 22px 16px;
}
.upl__add,
.shot,
.retry,
.status {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  flex-direction: column;
}
.upl__add {
  border: 1px dashed var(--edge);
  border-radius: var(--r-lg);
  padding: 22px;
  background: var(--panel);
  color: var(--hi);
  min-height: 180px;
}
.upl__add.start {
  grid-column: 1/-1;
  min-height: clamp(220px, 36vh, 400px);
}
.upl__add svg {
  width: 32px;
  height: 32px;
  stroke: currentColor;
  stroke-width: 2;
  fill: none;
}
.review-side {
  margin-left: 8px;
  padding-left: 12px;
  border-left: 1px solid var(--edge);
}
.shot[draggable='true'] {
  cursor: grab;
}
.upl__item.target .shot {
  outline: 2px solid var(--att);
  outline-offset: 2px;
}
.dropping {
  outline: 2px solid var(--att);
}
.dropping > * {
  pointer-events: none;
}
.shot {
  aspect-ratio: 16/9;
}
.shot img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.upl__act {
  gap: 4px;
  margin-top: 6px;
}
.upl__btn {
  min-width: 38px;
  min-height: 38px;
  padding: 0 7px;
}
.upl__btn:disabled {
  color: var(--edge);
  cursor: not-allowed;
}
.upl__btn--rm {
  margin-left: auto;
}
.status,
.retry {
  color: var(--att);
  overflow-wrap: anywhere;
  padding: 12px;
  text-align: center;
}
.review {
  grid-template-columns: minmax(0, 2.3fr) minmax(260px, 1fr);
  gap: 32px;
}
.edit {
  gap: 18px;
  margin: 20px 0;
}
@media (hover: hover) {
  .o:hover,
  .sides button:hover,
  .upl__add:hover,
  .upl__btn:enabled:hover {
    color: var(--hi);
    background: var(--hover);
  }
  .location:hover,
  .location[aria-pressed='true'],
  .upl__add:hover {
    border-color: var(--att);
  }
  .location:hover .plan {
    transform: translate(-5%, -4%) rotate(-5deg) scale(1.09);
  }
  .location:hover .scene {
    opacity: 0.8;
  }
  .st:enabled:hover,
  .chosen:hover,
  .edit button:hover {
    color: var(--hi);
  }
}
@media (prefers-reduced-motion: no-preference) {
  .form.changing {
    animation: step-in 0.28s var(--ease);
  }
  @keyframes step-in {
    from {
      opacity: 0.45;
      translate: calc(15px * var(--dir)) 0;
    }
  }
  .agent,
  .preview,
  .opts,
  .fld--2,
  .shot-enter-active,
  .done {
    animation: rise 0.26s var(--ease) backwards;
  }
  .done__heading path {
    stroke-dasharray: 1;
    animation: draw-check .36s .12s var(--ease) backwards;
  }
  @keyframes draw-check {
    from { stroke-dashoffset: 1; }
  }
  .done__entry, .done__actions {
    animation: rise .32s .08s var(--ease) backwards;
  }
  .done__actions { animation-delay: .14s; }
  .shot-move,
  .plan {
    transition: transform 0.3s var(--ease);
  }
  .scene {
    transition: opacity 0.3s;
  }
  .o,
  .sides button,
  .upl__add {
    transition:
      background-color 0.16s,
      color 0.16s,
      border-color 0.16s;
  }
  .form__foot .icon {
    transition: translate 0.2s var(--ease);
  }
  .form__foot button:hover .icon {
    translate: 3px 0;
  }
}
@media (max-width: 1150px) {
  .locations {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}
@media (max-width: 900px) {
  .grid,
  .review {
    grid-template-columns: minmax(0, 1fr);
    gap: 18px;
  }
  .summary {
    display: none;
  }
  .locations {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .head h1 {
    font-size: 24px;
  }
  .st {
    font-size: 14px;
    gap: 6px;
  }
  .head {
    margin-bottom: 20px;
  }
  .stepper {
    margin-bottom: 20px;
  }
  .form__foot.sticky {
    position: sticky;
    bottom: 56px;
    z-index: 3;
    padding-block: 12px;
    background: var(--bg);
  }
  .inp,
  .upl__btn,
  .upl__add,
  .skills .o {
    scroll-margin-block: calc(var(--rail) + 12px) 166px;
  }
  .form__foot {
    flex-wrap: wrap;
    gap: 8px;
  }
  .form__foot .muted:not(:empty) {
    order: -1;
    flex-basis: 100%;
    text-align: left;
  }
  .form__foot .btn--primary {
    margin-left: auto;
  }
}
@media (max-width: 610px) {
  .locations {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }
  .o.location {
    padding: 10px;
  }
  .location strong {
    font-size: 15px;
  }
  .fld--2 {
    grid-template-columns: minmax(0, 1fr);
  }
  .heroes {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .heroes .o {
    padding: 6px 2px;
    gap: 4px;
    font-size: 13px;
  }
  .heroes img {
    width: 27px;
    height: 27px;
  }
  .skills {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .skills .o {
    padding: 6px 3px;
    font-size: 13px;
  }
  .st,
  .st span {
    font-size: 13px;
  }
  .edit {
    margin: 10px 0 0;
    padding: 12px 0;
  }
  .review h2 {
    font-size: 21px;
  }
  .row {
    gap: 8px;
  }
}
@media (max-width: 360px) {
  .heroes {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .st span {
    display: none;
  }
}
</style>
