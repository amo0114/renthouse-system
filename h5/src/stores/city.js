import { defineStore } from "pinia";
import { ref } from "vue";

export const useCityStore = defineStore("city", () => {
  const currentCity = ref("北京");

  function setCity(city) {
    currentCity.value = city;
  }

  return {
    currentCity,
    setCity,
  };
});
