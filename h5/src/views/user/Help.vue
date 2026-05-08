<template>
  <div class="help-page">
    <van-nav-bar
      title="帮助中心"
      left-arrow
      @click-left="$router.back()"
      fixed
      placeholder
    />

    <div class="help-content">
      <van-collapse v-model="activeNames">
        <van-collapse-item title="账号与安全" name="1" icon="user-circle-o">
          <p class="answer">
            <strong>忘记密码怎么办？</strong><br>
            您可以在登录界面点击“忘记密码”，通过绑定的手机号或邮箱获取验证码，重新设置新密码。如果无法接收验证码，请联系平台客服。
          </p>
          <p class="answer">
            <strong>如何修改绑定的手机号？</strong><br>
            请前往“我的 - 个人信息”页面，点击手机号一栏进行更换。为保障账号安全，更换时需要验证原手机号。
          </p>
        </van-collapse-item>

        <van-collapse-item title="预约与看房" name="2" icon="calendar-o">
          <p class="answer">
            <strong>预约看房后，房东一直未确认怎么办？</strong><br>
            房东通常会在24小时内处理您的预约申请。如果超过24小时仍未处理，您可以尝试在房源详情页直接给房东留言，或取消该预约并重新申请其他时间。
          </p>
          <p class="answer">
            <strong>看房完成后如何推进签约？</strong><br>
            双方达成意向后，租客可以在“我的预约 - 已完成”的记录中，或直接在房源详情页点击“申请签约”来发起线上电子合同流程。
          </p>
        </van-collapse-item>

        <van-collapse-item title="合同与账单" name="3" icon="description-o">
          <p class="answer">
            <strong>电子合同有法律效力吗？</strong><br>
            本平台生成的电子房屋租赁合同符合《中华人民共和国民法典》及电子签名相关法律法规要求，双方完成实名认证并签署后，与纸质合同具有同等法律效力。
          </p>
          <p class="answer">
            <strong>押金什么时候可以退还？</strong><br>
            合同到期或提前解约且双方完成房屋交接（包含水电煤物业等费用结清及房屋设施完好确认）后，房东应在合同约定的期限内（一般为3-7个工作日）退还押金。
          </p>
        </van-collapse-item>

        <van-collapse-item title="售后与报修" name="4" icon="service-o">
          <p class="answer">
            <strong>入住后发现家电损坏如何处理？</strong><br>
            您可以进入“我的 - 报修处理”，提交图文并茂的报修工单。根据合同约定，自然损耗引起的故障一般由房东承担维修费用并负责联系人员上门。
          </p>
        </van-collapse-item>
      </van-collapse>

      <div class="contact-service">
        <p>没有找到您的问题？</p>
        <van-button icon="phone-o" type="primary" plain round size="small" @click="callService">
          联系人工客服
        </van-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue';
import { showToast } from 'vant';

const activeNames = ref(['1']);

const callService = () => {
  showToast('客服系统正在建设中');
};
</script>

<style lang="scss" scoped>
@import '@/styles/variables.scss';

.help-page {
  min-height: 100vh;
  background-color: $background-color;
}

.help-content {
  padding: 12px;
}

.answer {
  font-size: 14px;
  color: $text-color-secondary;
  line-height: 1.6;
  margin-bottom: 12px;
  
  &:last-child {
    margin-bottom: 0;
  }

  strong {
    color: $text-color;
    display: inline-block;
    margin-bottom: 4px;
  }
}

.contact-service {
  margin-top: 32px;
  text-align: center;
  color: $text-color-secondary;
  font-size: 13px;

  p {
    margin-bottom: 12px;
  }
}
</style>