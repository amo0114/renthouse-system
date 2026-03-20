// ==========================================
// Viewport 工具函数 - 解决移动端 100vh 问题
// ==========================================
// 问题背景：
// - iOS Safari 地址栏展开/收起时，100vh 不会动态更新
// - 软键盘弹起时，100vh 包含键盘高度，导致布局错乱
// 解决方案：
// - 使用 100dvh (dynamic viewport height) 替代 100vh
// - 提供兼容性回退方案
// ==========================================

/**
 * 获取当前动态视口高度
 * dvh 在 iOS Safari 15.4+ 支持，旧浏览器回退到 vh
 */
export function getDynamicViewportHeight() {
  // 优先使用 visualViewport API
  if (window.visualViewport) {
    return window.visualViewport.height
  }
  // 回退到 innerHeight
  return window.innerHeight
}

/**
 * 设置 CSS 变量 --vh，用于 CSS 中 calc(var(--vh, 1vh) * 100)
 * 兼容性更好的方案
 */
export function setViewportHeightCSS() {
  const vh = window.innerHeight * 0.01
  document.documentElement.style.setProperty('--vh', `${vh}px`)
}

/**
 * 初始化视口高度监听
 * 在 App.vue 中调用一次即可
 */
export function initViewportHeight() {
  // 初始设置
  setViewportHeightCSS()

  // 监听视口变化
  if (window.visualViewport) {
    window.visualViewport.addEventListener('resize', setViewportHeightCSS)
  } else {
    window.addEventListener('resize', setViewportHeightCSS)
  }
}

/**
 * 销毁视口高度监听
 */
export function destroyViewportHeight() {
  if (window.visualViewport) {
    window.visualViewport.removeEventListener('resize', setViewportHeightCSS)
  } else {
    window.removeEventListener('resize', setViewportHeightCSS)
  }
}

/**
 * CSS 兼容性写法 mixin (用于 SCSS)
 * 在需要使用全屏高度的地方使用:
 * @include full-height();
 *
 * 或者直接使用 CSS 变量:
 * height: 100dvh;
 * height: calc(var(--vh, 1vh) * 100); // 回退方案
 */
