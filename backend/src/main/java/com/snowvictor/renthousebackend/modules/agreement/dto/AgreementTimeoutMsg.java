package com.snowvictor.renthousebackend.modules.agreement.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AgreementTimeoutMsg {
    private Long agreementId;
    /** 可选：用于防旧消息误杀续期后的合同 */
    private Long deadlineEpochMs;
}
