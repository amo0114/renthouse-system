<template>
  <div class="tags-view-container">
    <el-scrollbar class="tags-view-wrapper">
      <router-link
        v-for="tag in visitedViews"
        :key="tag.path"
        :to="{ path: tag.path }"
        :class="['tags-view-item', { active: isActive(tag) }]"
        @click.middle="!isAffix(tag) ? closeSelectedTag(tag) : ''"
        @contextmenu.prevent="openMenu(tag, $event)"
      >
        {{ tag.title }}
        <el-icon
          v-if="!isAffix(tag)"
          class="el-icon-close"
          @click.prevent.stop="closeSelectedTag(tag)"
        >
          <Close />
        </el-icon>
      </router-link>
    </el-scrollbar>
    
    <ul v-show="visible" :style="{ left: left + 'px', top: top + 'px' }" class="contextmenu">
      <li @click="refreshSelectedTag(selectedTag)">刷新</li>
      <li v-if="!isAffix(selectedTag)" @click="closeSelectedTag(selectedTag)">关闭</li>
      <li @click="closeOthersTags">关闭其他</li>
      <li @click="closeAllTags">关闭全部</li>
    </ul>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import { Close } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()

const visible = ref(false)
const top = ref(0)
const left = ref(0)
const selectedTag = ref({})

const visitedViews = computed(() => appStore.visitedViews)

function isActive(tag) { return tag.path === route.path }
function isAffix(tag) { return tag.affix }

function addTags() {
  const { name } = route
  if (name) {
    appStore.addVisitedView(route)
    appStore.addCachedView(route)
  }
}

function refreshSelectedTag(view) {
  if (!view?.path) return
  appStore.delCachedView(view)
  router.replace({
    path: `/redirect${view.fullPath || view.path}`,
    query: view.name ? { name: view.name } : undefined
  })
}

function closeSelectedTag(view) {
  appStore.delVisitedView(view)
  appStore.delCachedView(view)
  if (isActive(view)) toLastView()
}

function closeOthersTags() {
  router.push(selectedTag.value)
  appStore.delOthersViews(selectedTag.value)
}

function closeAllTags() {
  appStore.delAllViews()
  toLastView()
}

function toLastView() {
  const latestView = visitedViews.value.slice(-1)[0]
  if (latestView) {
    router.push(latestView.fullPath || latestView.path)
  } else {
    router.push('/')
  }
}

function openMenu(tag, e) {
  const menuMinWidth = 105
  const offsetWidth = document.body.offsetWidth
  const maxLeft = offsetWidth - menuMinWidth
  const leftPos = e.clientX + 15
  left.value = leftPos > maxLeft ? maxLeft : leftPos
  top.value = e.clientY
  visible.value = true
  selectedTag.value = tag
}

function closeMenu() {
  visible.value = false
}

watch(() => route.path, () => addTags())
watch(visible, (value) => {
  if (value) document.body.addEventListener('click', closeMenu)
  else document.body.removeEventListener('click', closeMenu)
})

onMounted(() => addTags())
</script>

<style lang="scss" scoped>
.tags-view-container {
  height: 36px;
  width: 100%;
  background: var(--bg-panel);
  border-bottom: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;

  .tags-view-wrapper {
    width: 100%;
    
    :deep(.el-scrollbar__wrap) {
      display: flex;
      align-items: center;
    }

    .tags-view-item {
      display: inline-flex;
      align-items: center;
      height: 26px;
      line-height: 26px;
      padding: 0 10px;
      margin-left: 6px;
      font-size: 12px;
      color: var(--text-secondary);
      background: transparent;
      border-radius: var(--radius-tag);
      border: 1px solid transparent;
      transition: all var(--anim-hover);
      text-decoration: none;

      &:first-of-type {
        margin-left: 16px;
      }

      &:hover {
        background: var(--bg-base);
        color: var(--text-primary);
      }

      &.active {
        background: var(--bg-base);
        color: var(--text-primary);
        border-color: var(--border-subtle);
        font-weight: 500;
      }

      .el-icon-close {
        margin-left: 6px;
        border-radius: 50%;
        width: 14px;
        height: 14px;
        display: flex;
        align-items: center;
        justify-content: center;
        
        &:hover {
          background-color: var(--border-strong);
        }
      }
    }
  }

  .contextmenu {
    margin: 0;
    background: var(--bg-panel);
    z-index: 3000;
    position: fixed;
    list-style-type: none;
    padding: 4px 0;
    border-radius: 8px;
    font-size: 12px;
    font-weight: 500;
    color: var(--text-primary);
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
    border: 1px solid var(--border-subtle);

    li {
      margin: 0;
      padding: 8px 16px;
      cursor: pointer;
      transition: background-color var(--anim-hover);

      &:hover {
        background-color: var(--bg-base);
      }
    }
  }
}
</style>
