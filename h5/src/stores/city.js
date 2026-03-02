import { defineStore } from "pinia";
import { computed, ref } from "vue";

const STORAGE_KEY = "h5_city_selection_v1";

const DEFAULT_SELECTION = {
  cityName: "北京",
  cityAdcode: "110000",
  districtName: "",
  districtAdcode: "",
  poiName: "",
  centerLng: null,
  centerLat: null,
  source: "default",
  locating: false,
  locSource: "default",
};

const parseJSON = (raw) => {
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch (e) {
    return null;
  }
};

const normalizeName = (value) => {
  if (value === null || value === undefined) return "";
  const text = String(value).trim();
  if (!text || text === "[]" || text === "{}" || text === "null") return "";
  return text;
};

// 头部展示阈值：超过后优先降级到区县，避免挤压品牌标题
const HEADER_NAME_MAX_WEIGHT = 12;

const calcTextWeight = (text = "") => {
  let weight = 0;
  for (const ch of String(text)) {
    // 中文等宽字符按 2 计，英文数字按 1 计
    weight += /[\u4e00-\u9fa5]/.test(ch) ? 2 : 1;
  }
  return weight;
};

export const useCityStore = defineStore("city", () => {
  const saved = parseJSON(localStorage.getItem(STORAGE_KEY));
  const selection = ref({
    ...DEFAULT_SELECTION,
    ...(saved && typeof saved === "object" ? saved : {}),
  });

  function setCity(city) {
    if (typeof city === "string") {
      setSelection({
        cityName: city.trim() || DEFAULT_SELECTION.cityName,
        districtName: "",
        districtAdcode: "",
        source: "manual",
      });
      return;
    }
    if (city && typeof city === "object") {
      setSelection(city);
    }
  }

  function setSelection(payload = {}) {
    const next = {
      ...selection.value,
      ...payload,
    };
    next.cityName = normalizeName(next.cityName) || DEFAULT_SELECTION.cityName;
    next.cityAdcode = normalizeName(next.cityAdcode);
    next.districtName = normalizeName(next.districtName);
    next.districtAdcode = normalizeName(next.districtAdcode);
    next.poiName = normalizeName(next.poiName);
    next.locSource = normalizeName(next.locSource) || next.source || "manual";
    next.locating = Boolean(next.locating);
    selection.value = next;
    localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  }

  function setDistrict(payload = {}) {
    setSelection({
      districtName: payload.districtName || "",
      districtAdcode: payload.districtAdcode || "",
      centerLng: payload.centerLng ?? selection.value.centerLng,
      centerLat: payload.centerLat ?? selection.value.centerLat,
      source: payload.source || "manual",
    });
  }

  function clearDistrict() {
    setSelection({
      districtName: "",
      districtAdcode: "",
      poiName: "",
    });
  }

  const currentCity = computed(() => selection.value.cityName || DEFAULT_SELECTION.cityName);
  const displayName = computed(() => {
    const poi = selection.value.poiName;
    if (poi && calcTextWeight(poi) <= HEADER_NAME_MAX_WEIGHT) {
      return poi;
    }
    if (selection.value.districtName) return selection.value.districtName;
    return currentCity.value;
  });

  return {
    selection,
    currentCity,
    displayName,
    setCity,
    setSelection,
    setDistrict,
    clearDistrict,
  };
});
