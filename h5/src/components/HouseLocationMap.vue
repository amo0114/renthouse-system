<template>
  <div class="house-location-map">
    <template v-if="hasCoords">
      <div ref="mapRef" class="map-canvas"></div>
      <div v-if="loadError" class="map-error">
        <van-icon name="warning-o" size="20" />
        <span>{{ errorMessage }}</span>
      </div>
      <div class="map-overlay">
        <p class="address-text">{{ address }}</p>
        <button type="button" class="external-btn" @click.stop="openInAmap">
          <van-icon name="guide-o" size="14" />
          <span>导航</span>
        </button>
      </div>
    </template>
    <div v-else class="map-mock">
      <van-icon name="location" size="32" color="#ff976a" />
      <p class="mock-text">{{ address || '暂无位置信息' }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import AMapLoader from '@amap/amap-jsapi-loader'
import { showToast } from 'vant'

const props = defineProps({
  longitude: { type: [Number, String], default: null },
  latitude:  { type: [Number, String], default: null },
  title:     { type: String, default: '' },
  address:   { type: String, default: '' }
})

const mapRef = ref(null)
const loadError = ref(false)
const errorMessage = ref('地图加载失败')
let mapInstance = null
let markerInstance = null
let isUnmounted = false

const hasCoords = computed(() => {
  const lng = Number(props.longitude)
  const lat = Number(props.latitude)
  return Number.isFinite(lng) && Number.isFinite(lat) && lng !== 0 && lat !== 0
})

const initMap = async () => {
  if (!hasCoords.value || !mapRef.value || mapInstance) return

  const key = import.meta.env.VITE_AMAP_JSAPI_KEY
  if (!key) {
    errorMessage.value = '高德 JSAPI Key 未配置'
    loadError.value = true
    return
  }

  // 高德 JSAPI 2.0 安全密钥（若已配置）
  const securityCode = import.meta.env.VITE_AMAP_JSAPI_SECURITY_CODE
  if (securityCode && !window._AMapSecurityConfig) {
    window._AMapSecurityConfig = { securityJsCode: securityCode }
  }

  try {
    const AMap = await AMapLoader.load({
      key,
      version: '2.0',
      plugins: ['AMap.Marker']
    })
    if (isUnmounted || !mapRef.value) return

    const center = [Number(props.longitude), Number(props.latitude)]
    mapInstance = new AMap.Map(mapRef.value, {
      center,
      zoom: 16,
      viewMode: '2D',
      doubleClickZoom: false
    })
    markerInstance = new AMap.Marker({
      position: center,
      title: props.title || props.address || '',
      map: mapInstance
    })
  } catch (e) {
    console.error('[HouseLocationMap] AMap 加载失败', e)
    errorMessage.value = '地图加载失败'
    loadError.value = true
  }
}

const openInAmap = () => {
  if (!hasCoords.value) {
    showToast('暂无位置坐标信息')
    return
  }
  const name = encodeURIComponent(props.title || props.address || '目的地')
  window.location.href =
    `https://uri.amap.com/navigation?to=${props.longitude},${props.latitude},${name}` +
    `&mode=car&src=mypage&callnative=1`
}

onMounted(() => initMap())

onBeforeUnmount(() => {
  isUnmounted = true
  try {
    markerInstance?.setMap(null)
    mapInstance?.destroy()
  } catch (e) {
    // ignore destroy errors
  }
  mapInstance = null
  markerInstance = null
})

// 坐标变更（如父组件更新）时同步地图中心
watch(
  () => [props.longitude, props.latitude],
  () => {
    if (!hasCoords.value) return
    if (!mapInstance) {
      initMap()
      return
    }
    const center = [Number(props.longitude), Number(props.latitude)]
    mapInstance.setCenter(center)
    markerInstance?.setPosition(center)
  }
)

defineExpose({ openInAmap })
</script>

<style lang="scss" scoped>
.house-location-map {
  position: relative;
  width: 100%;
  height: 180px;
  border-radius: 8px;
  overflow: hidden;
  background: #f0f2f5;

  .map-canvas {
    width: 100%;
    height: 100%;
  }

  .map-error {
    position: absolute;
    inset: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    font-size: 13px;
    color: #969799;
    background: #f7f8fa;
  }

  .map-mock {
    position: relative;
    height: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 8px;
    background:
      #f0f2f5
      url('data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100" viewBox="0 0 100 100"><path d="M0 0 L100 100 M100 0 L0 100" stroke="%23e8ebf2" stroke-width="1"/></svg>')
      repeat;

    .mock-text {
      margin: 0;
      font-size: 13px;
      color: #646566;
      text-align: center;
      padding: 0 16px;
    }
  }

  .map-overlay {
    position: absolute;
    left: 8px;
    right: 8px;
    bottom: 8px;
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 6px 10px;
    background: rgba(255, 255, 255, 0.92);
    border-radius: 6px;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
    backdrop-filter: blur(4px);

    .address-text {
      flex: 1;
      margin: 0;
      font-size: 12px;
      color: #323233;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .external-btn {
      display: inline-flex;
      align-items: center;
      gap: 2px;
      padding: 4px 10px;
      font-size: 12px;
      color: #fff;
      background: #16a085;
      border: none;
      border-radius: 14px;
      cursor: pointer;
      flex-shrink: 0;
    }
  }
}
</style>
