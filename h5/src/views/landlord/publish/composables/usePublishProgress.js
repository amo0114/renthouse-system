import { computed } from 'vue';

export function usePublishProgress(form) {
  // Define module field groups
  const modules = {
    identity: ['coverUrl', 'title', 'province', 'city', 'district', 'communityName', 'address', 'rent', 'rentType', 'houseType'],
    structure: ['roomNum', 'hallNum', 'toiletNum', 'area', 'floor', 'totalFloor', 'orientation', 'decoration', 'buildYear'],
    rules: ['deposit', 'payMethod', 'checkInTime', 'minLease'],
    attraction: ['facilities', 'description', 'imageUrls']
  };

  /**
   * Determine if a field is truly "filled" by the user.
   */
  const isFieldFilled = (field) => {
    const val = form[field];
    if (Array.isArray(val)) return val.length > 0;
    if (val === '' || val === null || val === undefined) return false;
    return true;
  };

  const getModuleStatus = (moduleKey) => {
    const fields = modules[moduleKey];
    const filledFields = fields.filter(isFieldFilled);

    const total = fields.length;
    const filled = filledFields.length;

    if (filled === 0) return { status: 'not_started', label: '未填写', count: total };
    if (filled < total) return { status: 'in_progress', label: `待补充 ${total - filled} 项`, count: total - filled };
    return { status: 'completed', label: '已完成', count: 0 };
  };

  const progress = computed(() => {
    const allFields = Object.values(modules).flat();
    const filledCount = allFields.filter(isFieldFilled).length;

    return Math.floor((filledCount / allFields.length) * 100);
  });

  const taskList = computed(() => [
    {
      key: 'identity',
      title: '基本信息',
      desc: '方式 / 类型 / 封面 / 标题 / 租金 / 位置',
      ...getModuleStatus('identity')
    },
    {
      key: 'structure',
      title: '房源规格',
      desc: '户型 / 面积 / 楼层 / 装修',
      ...getModuleStatus('structure')
    },
    {
      key: 'rules',
      title: '租约要求',
      desc: '押金 / 付款方式 / 租期',
      ...getModuleStatus('rules')
    },
    {
      key: 'attraction',
      title: '房源详情',
      desc: '配套设施 / 描述 / 更多照片',
      ...getModuleStatus('attraction')
    }
  ]);

  const nextIncompleteTask = computed(() => {
    return taskList.value.find(t => t.status !== 'completed') || taskList.value[0];
  });

  return {
    progress,
    taskList,
    nextIncompleteTask,
    getModuleStatus
  };
}
