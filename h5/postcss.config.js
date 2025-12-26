export default {
  plugins: {
    "postcss-px-to-viewport-8-plugin": {
      viewportWidth: 375, // 设计稿宽度
      unitPrecision: 5, // 转换精度
      viewportUnit: "vw", // 转换单位
      selectorBlackList: [], // 不转换的类名
      minPixelValue: 1, // 最小转换值
      mediaQuery: false, // 是否转换媒体查询
      exclude: [/node_modules/], // 排除文件
    },
  },
};
