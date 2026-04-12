<template>
  <canvas ref="canvasRef" class="chart-canvas"></canvas>
</template>

<script setup>
import { ref, onMounted, onUnmounted, watch, nextTick } from 'vue'
import F2 from '@antv/f2'

const props = defineProps({
  data: {
    type: Object,
    required: true
  }
})

const canvasRef = ref(null)
let chartInstance = null

const formatAmount = (amount) => {
  if (amount === null || amount === undefined || amount === '') return '0.00'
  const num = Number(amount)
  if (Number.isNaN(num)) return '0.00'
  return num.toFixed(2)
}

const renderChart = () => {
  if (!canvasRef.value) return

  // 销毁旧实例
  if (chartInstance) {
    chartInstance.destroy()
  }

  const { dates = [], amounts = [] } = props.data
  if (dates.length === 0) return

  // 转换数据格式
  const chartData = dates.map((date, index) => ({
    date,
    amount: amounts[index] || 0
  }))

  const width = canvasRef.value.offsetWidth
  const height = 180

  chartInstance = new F2.Chart({
    el: canvasRef.value,
    width,
    height,
    pixelRatio: window.devicePixelRatio
  })

  chartInstance.source(chartData, {
    amount: {
      tickCount: 5,
      formatter: (val) => {
        if (val >= 1000) {
          return (val / 1000).toFixed(1) + 'k'
        }
        return val
      }
    }
  })

  chartInstance.axis('date', {
    label: (text) => ({
      fontSize: 10,
      fill: '#999'
    }),
    line: {
      stroke: '#e5e5e5'
    }
  })

  chartInstance.axis('amount', {
    label: (text) => ({
      fontSize: 10,
      fill: '#999'
    }),
    grid: {
      stroke: '#f0f0f0'
    }
  })

  // 渐变填充
  chartInstance.area()
    .position('date*amount')
    .color('l(90) 0:rgba(22, 160, 133, 0.3) 1:rgba(22, 160, 133, 0.05)')
    .shape('smooth')

  // 折线
  chartInstance.line()
    .position('date*amount')
    .color('#16a085')
    .shape('smooth')
    .size(2)

  // 数据点
  chartInstance.point()
    .position('date*amount')
    .color('#16a085')
    .size(3)
    .style({
      lineWidth: 1,
      stroke: '#fff'
    })

  // Tooltip
  chartInstance.tooltip({
    showItemMarker: false,
    onShow: (ev) => {
      const { items } = ev
      items[0].name = '收入'
      items[0].value = `¥${formatAmount(items[0].value)}`
    }
  })

  chartInstance.render()
}

const handleResize = () => {
  if (chartInstance && canvasRef.value) {
    const width = canvasRef.value.offsetWidth
    chartInstance.changeSize(width, 180)
  }
}

watch(() => props.data, () => {
  nextTick(renderChart)
}, { deep: true })

onMounted(() => {
  nextTick(renderChart)
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  if (chartInstance) {
    chartInstance.destroy()
  }
})
</script>

<style lang="scss" scoped>
.chart-canvas {
  width: 100%;
  height: 180px;
  display: block;
}
</style>
