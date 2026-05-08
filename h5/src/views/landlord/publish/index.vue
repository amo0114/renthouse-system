<template>
  <div class="publish-page">
    <!-- Workbench Dashboard -->
    <div v-if="currentModule === 'dashboard'" class="dashboard-view">
      <van-nav-bar
        :title="isEdit ? '修改房源' : '发布房源'"
        left-text="返回"
        left-arrow
        fixed
        placeholder
        @click-left="router.back()"
      />

      <publish-hero-card 
        :form="form" 
        :progress="progress" 
        :house-type-label="houseTypeLabel"
        :is-edit="isEdit"
        :next-incomplete-task="nextIncompleteTask"
        :is-saving="isSaving"
        :is-pending="isPending"
        :has-draft="hasDraft"
        @preview="openModule('preview')"
        @edit="openModule"
      />

      <audit-banner v-if="isEdit && form.auditRemark" :remark="form.auditRemark" />

      <div class="task-list">
        <div class="section-header">
          <span class="dot"></span>
          填写详细内容
        </div>
        <publish-task-card
          v-for="task in taskList"
          :key="task.key"
          :task-key="task.key"
          :title="task.title"
          :desc="task.desc"
          :status="task.status"
          :label="task.label"
          @edit="openModule(task.key)"
        />
      </div>

      <operation-bar 
        :is-edit="isEdit"
        :submitting="submitting"
        :progress="progress"
        @save-draft="onSaveDraft"
        @submit="onSubmit"
      />
    </div>

    <!-- Module Editors -->
    <div v-else class="module-view">
      <module-identity 
        v-if="currentModule === 'identity'" 
        :form="form" 
        @cancel="closeModule" 
        @confirm="saveAndCloseModule"
        @after-read="afterReadCover"
      />
      <module-structure 
        v-if="currentModule === 'structure'" 
        :form="form" 
        :dict-options="dictOptions"
        @cancel="closeModule" 
        @confirm="saveAndCloseModule"
      />
      <module-rules 
        v-if="currentModule === 'rules'" 
        :form="form" 
        :dict-options="dictOptions"
        @cancel="closeModule" 
        @confirm="saveAndCloseModule"
      />
      <module-attraction 
        v-if="currentModule === 'attraction'" 
        :form="form" 
        :dict-options="dictOptions"
        v-model:file-list="fileList"
        @after-read="afterRead"
        @delete-image="deleteImage"
        @set-cover="setCover"
        @cancel="closeModule" 
        @confirm="saveAndCloseModule"
      />
      <div v-if="currentModule === 'preview'" class="preview-wrapper">
        <van-nav-bar title="发布效果预览" left-text="返回" left-arrow @click-left="closeModule" />
        <step-preview :form="form" :dict-options="dictOptions" :house-type-label="houseTypeLabel" />
      </div>
    </div>

    <!-- Draft Dialog -->
    <van-dialog
      v-model:show="showDraftDialog"
      title="恢复草稿"
      message="检测到上次未完成的内容，是否继续填写？"
      confirm-button-text="继续填写"
      cancel-button-text="不用了"
      show-cancel-button
      @confirm="applyDraft"
      @cancel="clearDraft"
    />
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { showToast, showLoadingToast } from 'vant';
import { publishHouse, updateHouse } from '@/api/landlord';

// Components
import PublishHeroCard from './components/PublishHeroCard.vue';
import PublishTaskCard from './components/PublishTaskCard.vue';
import ModuleIdentity from './components/ModuleIdentity.vue';
import ModuleStructure from './components/ModuleStructure.vue';
import ModuleRules from './components/ModuleRules.vue';
import ModuleAttraction from './components/ModuleAttraction.vue';
import StepPreview from './components/StepPreview.vue';
import AuditBanner from './components/AuditBanner.vue';
import OperationBar from './components/OperationBar.vue';

// Composables
import { usePublishForm } from './composables/usePublishForm';
import { usePublishUpload } from './composables/usePublishUpload';
import { usePublishDraft } from './composables/usePublishDraft';
import { usePublishProgress } from './composables/usePublishProgress';

const router = useRouter();
const route = useRoute();
const currentModule = ref('dashboard');
const submitting = ref(false);
const showDraftDialog = ref(false);

const { form, dictOptions, loadDicts, loadDetail, validateStep, houseTypeLabel } = usePublishForm();
const { fileList, afterRead, afterReadCover, deleteImage, setCover, syncFromFileList } = usePublishUpload(form);
const { isSaving, isPending, hasDraft, saveDraft, loadDraft, clearDraft } = usePublishDraft(form);
const { progress, taskList, nextIncompleteTask } = usePublishProgress(form);

const isEdit = computed(() => !!route.query.id);

onMounted(async () => {
  await loadDicts();
  
  if (isEdit.value) {
    await loadDetail(route.query.id);
    syncFromFileList(form.imageUrls, form.imageIds, form.coverUrl);
  } else {
    const draft = loadDraft();
    if (draft && (draft.communityName || draft.title || draft.rent)) {
      showDraftDialog.value = true;
    }
  }
});

const applyDraft = () => {
  const draft = loadDraft();
  if (draft) {
    Object.assign(form, draft);
    syncFromFileList(form.imageUrls, form.imageIds, form.coverUrl);
    showToast('已恢复上次填写内容');
  }
};

const openModule = (key) => {
  currentModule.value = key;
  window.scrollTo(0, 0);
};

const closeModule = () => {
  currentModule.value = 'dashboard';
};

const saveAndCloseModule = () => {
  saveDraft();
  currentModule.value = 'dashboard';
};

const onSaveDraft = () => {
  saveDraft();
  showToast({ type: 'success', message: '已保存到本地' });
};

const onSubmit = async () => {
  // 1. Full Business Validation
  for (let step = 1; step <= 3; step++) {
    const error = validateStep(step);
    if (error !== true) {
      showToast(error);
      return;
    }
  }

  submitting.value = true;
  showLoadingToast({ message: '提交中...', forbidClick: true });

  const submitData = {
    ...form,
    rent: Number(form.rent),
    deposit: Number(form.deposit),
    area: Number(form.area),
    roomNum: Number(form.roomNum),
    hallNum: Number(form.hallNum),
    toiletNum: Number(form.toiletNum),
    floor: Number(form.floor),
    totalFloor: Number(form.totalFloor),
    buildYear: Number(form.buildYear),
    minLease: Number(form.minLease),
    address: `${form.communityName} ${form.address}`.trim()
  };

  try {
    const res = isEdit.value 
      ? await updateHouse(form.id, submitData)
      : await publishHouse(submitData);
    
    if (res.code === 200) {
      clearDraft();
      showToast({ type: 'success', message: isEdit.value ? '修改成功' : '发布成功' });
      setTimeout(() => router.push('/landlord/houses'), 1500);
    } else {
      showToast(res.message || '操作失败');
    }
  } catch (err) {
    showToast('网络异常');
  } finally {
    submitting.value = false;
  }
};
</script>

<style lang="scss" scoped>
@import "@/styles/variables.scss";

.publish-page {
  min-height: 100vh;
  background: $background-color;
}

.dashboard-view {
  padding-bottom: 100px;
  
  .section-header {
    padding: 16px 16px 8px;
    font-size: 14px;
    color: #999;
    font-weight: 600;
    display: flex;
    align-items: center;
    gap: 6px;
    
    .dot {
      width: 3px;
      height: 12px;
      background: $primary-color;
      border-radius: 2px;
    }
  }
}

.module-view {
  animation: slideIn 0.3s ease;
}

@keyframes slideIn {
  from { transform: translateX(30px); opacity: 0; }
  to { transform: translateX(0); opacity: 1; }
}

.preview-wrapper {
  background: $background-color;
  min-height: 100vh;
}
</style>
