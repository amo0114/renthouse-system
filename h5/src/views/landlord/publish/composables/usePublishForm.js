import { reactive, ref, computed } from 'vue';
import { getDictList } from '@/api/dict';
import { getLandlordHouseDetail } from '@/api/landlord';
import { showToast } from 'vant';
import { normalizeFileUrl, normalizeFileUrls } from '@/utils/fileUrl';

export function usePublishForm() {
  const loading = ref(false);
  const loadingDict = ref(false);

  // 1. Initial State
  const form = reactive({
    id: null,
    title: '',
    province: '',
    city: '',
    cityAdcode: '',
    district: '',
    districtAdcode: '',
    communityName: '',
    address: '',
    rent: '',
    deposit: '',
    payMethod: '',
    rentType: null,
    houseType: null,
    area: '',
    roomNum: null,
    hallNum: null,
    toiletNum: null,
    floor: '',
    totalFloor: '',
    orientation: '',
    decoration: '',
    buildYear: '',
    facilities: [],
    description: '',
    coverUrl: '',
    checkInTime: '',
    minLease: null,
    imageUrls: [],
    imageIds: [],
    auditRemark: ''
  });

  const houseTypeLabel = computed(() => {
    if (form.houseType === null) return '';
    const labels = { 1: '住宅', 2: '公寓', 3: '别墅' };
    return labels[form.houseType] || '';
  });

  // 2. Dictionary Options
  const dictOptions = reactive({
    orientation: [],
    facility: [],
    payMethod: [],
    decoration: []
  });

  const normalizeDict = (list) => {
    if (!list || !Array.isArray(list)) return [];
    return list.map(item => ({
      label: item.label ?? item.dictLabel ?? item.name ?? '',
      value: item.value ?? item.dictValue ?? item.code ?? ''
    }));
  };

  const loadDicts = async () => {
    loadingDict.value = true;
    try {
      const [orient, fac, pay, decor] = await Promise.all([
        getDictList('orientation'),
        getDictList('facility'),
        getDictList('pay_method'),
        getDictList('decoration')
      ]);

      dictOptions.orientation = normalizeDict(orient.data);
      dictOptions.facility = normalizeDict(fac.data);
      dictOptions.payMethod = normalizeDict(pay.data).map(i => ({ text: i.label, value: i.value }));
      dictOptions.decoration = normalizeDict(decor.data).map(i => ({ text: i.label, value: i.value }));

    } catch (err) {
      console.error('Failed to load dictionaries', err);
    } finally {
      loadingDict.value = false;
    }
  };

  // 3. Detail Loading (Edit Mode)
  const loadDetail = async (id) => {
    loading.value = true;
    try {
      const res = await getLandlordHouseDetail(id);
      const data = res.data;
      
      form.id = data.id;
      form.title = data.title;
      form.province = data.province;
      form.city = data.city;
      form.cityAdcode = data.cityAdcode;
      form.district = data.district;
      form.districtAdcode = data.districtAdcode;
      form.rent = data.monthlyRent;
      form.deposit = data.deposit;
      form.payMethod = data.payMethod;
      form.rentType = data.rentType;
      form.houseType = data.houseType;
      form.area = data.area;
      form.roomNum = data.roomNum;
      form.hallNum = data.hallNum;
      form.toiletNum = data.toiletNum;
      form.floor = data.floor;
      form.totalFloor = data.totalFloor;
      form.orientation = data.orientation;
      form.decoration = data.decoration;
      form.buildYear = data.buildYear;
      form.description = data.description;
      form.checkInTime = data.checkInTime;
      form.minLease = data.minLease;
      form.auditRemark = data.auditRemark;
      form.imageUrls = normalizeFileUrls(data.images || []);
      form.imageIds = data.imageIds || [];
      form.coverUrl = normalizeFileUrl(data.coverUrl);

      // Handle facilities
      if (data.facilities && Array.isArray(data.facilities)) {
        form.facilities = data.facilities.map(label => {
          const opt = dictOptions.facility.find(o => o.label === label);
          return opt ? opt.value : label;
        });
      }

      // Handle address split
      if (data.address) {
        const firstSpaceIdx = data.address.indexOf(' ');
        if (firstSpaceIdx > -1) {
          form.communityName = data.address.substring(0, firstSpaceIdx);
          form.address = data.address.substring(firstSpaceIdx + 1);
        } else {
          form.address = data.address;
          form.communityName = '';
        }
      }
    } catch (err) {
      console.error('Failed to load detail', err);
      showToast('获取详情失败');
    } finally {
      loading.value = false;
    }
  };

  // 4. Validation Schema
  const validateStep = (step) => {
    const rules = {
      1: () => {
        if (form.rentType === null) return '请选择租赁方式';
        if (form.houseType === null) return '请选择房屋类型';
        if (!form.province || !form.city || !form.district) return '请选择所在地区';
        if (!form.communityName) return '请填写小区名称';
        if (!form.address) return '请填写详细地址';
        return true;
      },
      2: () => {
        if (form.roomNum === null || form.hallNum === null || form.toiletNum === null) return '请配置房屋户型';
        if (!form.area || Number(form.area) < 1) return '面积至少为1平米';
        
        const f = Number(form.floor);
        const tf = Number(form.totalFloor);
        if (form.floor === '' || form.totalFloor === '' || isNaN(f) || isNaN(tf) || f <= 0 || tf <= 0) {
          return '楼层必须为正整数';
        }
        if (f > tf) return '所在楼层不能大于总楼层';
        
        if (!form.orientation) return '请选择朝向';
        if (!form.decoration) return '请选择装修情况';
        
        const year = Number(form.buildYear);
        const currentYear = new Date().getFullYear();
        if (!form.buildYear || isNaN(year) || year < 1900 || year > currentYear) {
          return `建造年份不合法 (1900-${currentYear})`;
        }
        
        if (!form.rent || Number(form.rent) <= 0) return '租金必须大于0';
        if (form.deposit === '' || form.deposit === null || Number(form.deposit) < 0) return '押金不能为空且不能为负数';
        if (!form.payMethod) return '请选择付款方式';
        if (!form.checkInTime) return '请选择入住时间';
        
        if (form.minLease === null || Number(form.minLease) < 1) return '最短租期至少为1个月';
        
        return true;
      },
      3: () => {
        if (!form.imageUrls.length) return '请至少上传一张房源图片';
        if (!form.coverUrl) return '请选择封面图';
        if (!form.facilities.length) return '请至少选择1项配套设施';
        if (!form.title) return '请填写房源标题';
        if (form.title.length > 100) return '标题过长';
        return true;
      }
    };
    return rules[step] ? rules[step]() : true;
  };

  return {
    form,
    dictOptions,
    loading,
    loadingDict,
    houseTypeLabel,
    loadDicts,
    loadDetail,
    validateStep
  };
}
