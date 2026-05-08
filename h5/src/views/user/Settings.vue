<template>
  <div class="settings-page">
    <van-nav-bar
      title="个人信息"
      left-arrow
      @click-left="$router.back()"
    />

    <div class="content">
      <!-- 1. 头像与身份卡 -->
      <div class="card profile-card">
        <div class="avatar-section">
          <van-uploader :after-read="afterRead" :max-count="1">
            <van-image
              round
              width="80"
              height="80"
              :src="form.avatar || defaultAvatar"
              fit="cover"
            />
          </van-uploader>
          <div class="role-tag">
            <van-tag type="primary" size="medium" v-if="form.role === 2">房东</van-tag>
            <van-tag type="success" size="medium" v-else-if="form.role === 3">租客</van-tag>
            <van-tag type="danger" size="medium" v-else-if="form.role === 1">管理员</van-tag>
          </div>
        </div>
        <div class="info-section">
          <van-field
            v-model="form.nickname"
            label="昵称"
            placeholder="请输入昵称"
            input-align="right"
          />
          <van-field
            v-model="form.username"
            label="用户名"
            readonly
            input-align="right"
          />
        </div>
      </div>

      <!-- 2. 基本信息卡 -->
      <div class="card">
        <div class="card-title">基本信息</div>
        <van-form ref="basicForm">
          <van-field
            v-model="form.mobile"
            label="手机号"
            placeholder="请输入手机号"
            input-align="right"
            :rules="[
              { pattern: /^1[3-9]\d{9}$/, message: '手机号格式错误' }
            ]"
          />
          <div class="field-hint" v-if="form.mobileMasked && form.mobile !== form.mobileMasked">
            当前绑定：{{ form.mobileMasked }}
          </div>
          <van-field
            v-model="form.email"
            label="邮箱"
            placeholder="请输入邮箱"
            input-align="right"
            :rules="[
              { pattern: /.+@.+\..+/, message: '邮箱格式错误' }
            ]"
          />
          <van-field name="gender" label="性别" input-align="right">
            <template #input>
              <van-radio-group v-model="form.gender" direction="horizontal">
                <van-radio :name="1">男</van-radio>
                <van-radio :name="2">女</van-radio>
                <van-radio :name="0">未知</van-radio>
              </van-radio-group>
            </template>
          </van-field>
        </van-form>
      </div>

      <!-- 3. 实名信息卡 -->
      <div class="card">
        <div class="card-title">
          实名信息
          <span v-if="form.role === 2 && (!form.realName || !form.idCard)" class="error-tip">
            (房东必填)
          </span>
        </div>
        <van-form ref="realNameForm">
          <van-field
            v-model="form.realName"
            label="真实姓名"
            placeholder="请输入真实姓名"
            input-align="right"
            :required="form.role === 2"
            :rules="[{ required: form.role === 2, message: '请填写真实姓名' }]"
          />
          <van-field
            v-model="form.idCard"
            label="身份证号"
            placeholder="请输入身份证号"
            input-align="right"
            :required="form.role === 2"
            :rules="[
              { required: form.role === 2, message: '请填写身份证号' },
              { pattern: /(^\d{15}$)|(^\d{18}$)|(^\d{17}(\d|X|x)$)/, message: '身份证号格式错误' }
            ]"
          />
          <div class="field-hint" v-if="form.idCardMasked && form.idCard !== form.idCardMasked">
            当前绑定：{{ form.idCardMasked }}
          </div>
        </van-form>
      </div>

      <!-- 4. 安全区 -->
      <div class="card security-card">
        <van-cell title="修改密码" is-link @click="showPasswordDialog = true" />
      </div>
    </div>

    <!-- 5. 底部保存按钮 -->
    <div class="bottom-action">
      <van-button type="primary" block round @click="onSave" :loading="loading">保存修改</van-button>
    </div>

    <!-- 修改密码弹窗 -->
    <van-dialog v-model:show="showPasswordDialog" title="修改密码" show-cancel-button @confirm="onChangePassword" :before-close="beforePasswordClose">
      <van-form ref="passwordFormRef">
        <van-field
          v-model="passwordForm.oldPassword"
          type="password"
          label="旧密码"
          placeholder="请输入旧密码"
          :rules="[{ required: true, message: '请输入旧密码' }]"
        />
        <van-field
          v-model="passwordForm.newPassword"
          type="password"
          label="新密码"
          placeholder="请输入新密码"
          :rules="[{ required: true, message: '请输入新密码' }]"
        />
        <van-field
          v-model="passwordForm.confirmPassword"
          type="password"
          label="确认密码"
          placeholder="请再次输入新密码"
          :rules="[{ validator: validateConfirmPassword, message: '两次密码不一致' }]"
        />
      </van-form>
    </van-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, reactive } from 'vue';
import { useRouter } from 'vue-router';
import { showToast, showSuccessToast } from 'vant';
import { getUserProfile, updateUserProfile, updateUserPassword } from '@/api/user';
import { uploadFile } from '@/api/file';
import { useUserStore } from '@/stores/user';
import defaultAvatarImg from '@/assets/vue.svg'; // Use a default image if needed

const defaultAvatar = defaultAvatarImg;

const router = useRouter();
const userStore = useUserStore();

const loading = ref(false);
const showPasswordDialog = ref(false);
const basicForm = ref(null);
const realNameForm = ref(null);
const passwordFormRef = ref(null);

const form = reactive({
  id: null,
  username: '',
  nickname: '',
  mobile: '',
  mobileMasked: '',
  email: '',
  avatar: '',
  avatarFileId: '',
  gender: 0,
  realName: '',
  idCard: '',
  idCardMasked: '',
  role: 3
});

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
});

onMounted(() => {
  fetchProfile();
});

const fetchProfile = async () => {
  try {
    const res = await getUserProfile();
    if (res.code === 200) {
      Object.assign(form, res.data);
    }
  } catch (error) {
    console.error(error);
  }
};

const onSave = async () => {
  try {
    loading.value = true;
    // Validate forms
    await basicForm.value.validate();
    await realNameForm.value.validate();

    const res = await updateUserProfile({
      nickname: form.nickname,
      mobile: form.mobile,
      email: form.email,
      avatar: form.avatar,
      avatarFileId: form.avatarFileId,
      gender: form.gender,
      realName: form.realName,
      idCard: form.idCard
    });
    if (res.code === 200) {
      // 同步刷新全局用户信息，避免上一页头像/昵称仍是旧值
      try {
        await userStore.getUserInfo();
      } catch (e) {
        console.warn('刷新全局用户信息失败', e);
      }
      showSuccessToast({
        message: '保存成功',
        duration: 1200,
        onClose: () => router.back()
      });
    } else {
      showToast(res.msg);
    }
  } catch (error) {
    if (error && error.length > 0) {
      // Form validation error
      showToast('请检查表单输入');
    } else {
      console.error(error);
    }
  } finally {
    loading.value = false;
  }
};

const afterRead = async (file) => {
  file.status = 'uploading';
  file.message = '上传中...';

  try {
    const res = await uploadFile(file.file, 'USER_AVATAR');
    if (res.code === 200) {
      form.avatar = res.data.fullUrl || res.data.url;
      form.avatarFileId = res.data.fileId;
      file.status = 'done';
      file.message = '上传成功';
    } else {
      file.status = 'failed';
      file.message = '上传失败';
      showToast(res.msg);
    }
  } catch (error) {
    file.status = 'failed';
    file.message = '上传失败';
    console.error(error);
  }
};

const validateConfirmPassword = (val) => {
  return val === passwordForm.newPassword;
};

const onChangePassword = () => {
  // Logic handled in beforePasswordClose because we need async validation
};

const beforePasswordClose = async (action) => {
  if (action === 'confirm') {
    try {
      await passwordFormRef.value.validate();
      const res = await updateUserPassword({
        oldPassword: passwordForm.oldPassword,
        newPassword: passwordForm.newPassword
      });
      if (res.code === 200) {
        showSuccessToast('密码修改成功');
        // Clear form
        passwordForm.oldPassword = '';
        passwordForm.newPassword = '';
        passwordForm.confirmPassword = '';
        return true;
      } else {
        showToast(res.msg);
        return false;
      }
    } catch (error) {
       return false;
    }
  } else {
    return true;
  }
};

</script>

<style lang="scss" scoped>
.settings-page {
  min-height: 100vh;
  background-color: #f7f8fa;
  padding-bottom: 80px;

  .content {
    padding: 12px;
  }

  .card {
    background: #fff;
    border-radius: 8px;
    margin-bottom: 12px;
    padding: 12px;
    box-shadow: 0 1px 2px rgba(0,0,0,0.05);

    .card-title {
      font-size: 14px;
      font-weight: bold;
      color: #333;
      margin-bottom: 12px;
      display: flex;
      align-items: center;

      .error-tip {
        color: #ee0a24;
        font-size: 12px;
        margin-left: 8px;
        font-weight: normal;
      }
    }
  }

  .field-hint {
    font-size: 12px;
    color: #969799;
    padding: 0 16px 8px;
  }

  .profile-card {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 20px 12px;

    .avatar-section {
      display: flex;
      flex-direction: column;
      align-items: center;
      margin-bottom: 12px;
      position: relative;

      .role-tag {
        margin-top: -10px;
        z-index: 1;
      }
    }

    .info-section {
      width: 100%;
    }
  }

  .security-card {
    padding: 0;
    overflow: hidden;
  }

  .bottom-action {
    position: fixed;
    bottom: 0;
    left: 0;
    right: 0;
    padding: 12px 16px;
    background: #fff;
    box-shadow: 0 -2px 10px rgba(0,0,0,0.05);
    z-index: 10;
  }
}
</style>
