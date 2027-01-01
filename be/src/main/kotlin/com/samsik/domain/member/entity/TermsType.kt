package com.samsik.domain.member.entity

/** 동의받는 약관의 종류. 이름이 그대로 DB에 저장된다. */
enum class TermsType {
    /** 이용약관 */
    SERVICE,

    /** 개인정보 수집과 이용 */
    PRIVACY,

    /** 만 14세 이상 확인 */
    AGE_OVER_14,
}
