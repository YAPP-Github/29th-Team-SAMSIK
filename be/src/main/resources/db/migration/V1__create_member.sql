CREATE TABLE member (
    member_id            bigserial PRIMARY KEY,
    member_link_id       varchar(50),
    nickname             varchar(50),
    profile_image_url    varchar(2048),
    introduction         varchar(1000),
    occupation           varchar(100),
    phone_number         varchar(255),
    profile_completed_at timestamptz,
    withdrawn_at         timestamptz,
    anonymized_at        timestamptz,
    created_at           timestamptz NOT NULL,
    updated_at           timestamptz NOT NULL,
    version              bigint      NOT NULL,
    CONSTRAINT ck_member_nickname_not_blank CHECK (btrim(nickname) <> ''),
    CONSTRAINT uq_member_link_id UNIQUE (member_link_id),
    CONSTRAINT ck_member_link_id_format CHECK (member_link_id ~ '^[a-z0-9_]+$'),
    CONSTRAINT ck_member_profile_required
        CHECK (profile_completed_at IS NULL OR anonymized_at IS NOT NULL
            OR (member_link_id IS NOT NULL AND nickname IS NOT NULL)),
    CONSTRAINT ck_member_anonymized
        CHECK (anonymized_at IS NULL OR (
            withdrawn_at IS NOT NULL
            AND member_link_id IS NULL AND nickname IS NULL AND profile_image_url IS NULL AND introduction IS NULL
            AND occupation IS NULL AND phone_number IS NULL))
);
CREATE INDEX ix_member_anonymize_target ON member (withdrawn_at)
    WHERE withdrawn_at IS NOT NULL AND anonymized_at IS NULL;

CREATE TABLE member_social_account (
    member_social_account_id bigserial PRIMARY KEY,
    member_id        bigint       NOT NULL REFERENCES member (member_id),
    provider         varchar(20)  NOT NULL,
    provider_user_id varchar(255) NOT NULL,
    created_at       timestamptz  NOT NULL,
    CONSTRAINT uq_member_social_account_provider_user UNIQUE (provider, provider_user_id),
    CONSTRAINT uq_member_social_account_member_provider UNIQUE (member_id, provider)
);

CREATE TABLE member_terms_agreement (
    member_terms_agreement_id bigserial PRIMARY KEY,
    member_id     bigint      NOT NULL REFERENCES member (member_id),
    terms_type    varchar(30) NOT NULL,
    terms_version varchar(20) NOT NULL,
    agreed_at     timestamptz NOT NULL,
    CONSTRAINT uq_member_terms_agreement UNIQUE (member_id, terms_type, terms_version)
);

CREATE TABLE member_login_history (
    member_login_history_id bigserial PRIMARY KEY,
    member_id    bigint      NOT NULL REFERENCES member (member_id),
    provider     varchar(20) NOT NULL,
    ip_address   varchar(45),
    user_agent   varchar(512),
    logged_in_at timestamptz NOT NULL
);
CREATE INDEX ix_member_login_history_member ON member_login_history (member_id, logged_in_at DESC);
CREATE INDEX ix_member_login_history_logged_in_at ON member_login_history (logged_in_at);

COMMENT ON TABLE member IS '회원';
COMMENT ON COLUMN member.member_id IS '회원 ID';
COMMENT ON COLUMN member.member_link_id IS '링크 공개 ID';
COMMENT ON COLUMN member.nickname IS '닉네임';
COMMENT ON COLUMN member.profile_image_url IS '프로필 이미지 주소';
COMMENT ON COLUMN member.introduction IS '소개';
COMMENT ON COLUMN member.occupation IS '소속·직업';
COMMENT ON COLUMN member.phone_number IS '전화번호(암호화)';
COMMENT ON COLUMN member.profile_completed_at IS '프로필 완성 시각';
COMMENT ON COLUMN member.withdrawn_at IS '탈퇴 시각';
COMMENT ON COLUMN member.anonymized_at IS '익명화 시각';
COMMENT ON COLUMN member.created_at IS '생성 시각';
COMMENT ON COLUMN member.updated_at IS '수정 시각';
COMMENT ON COLUMN member.version IS '동시 수정 확인용 버전';

COMMENT ON TABLE member_social_account IS '회원 소셜 계정';
COMMENT ON COLUMN member_social_account.member_social_account_id IS '소셜 계정 ID';
COMMENT ON COLUMN member_social_account.member_id IS '회원 ID';
COMMENT ON COLUMN member_social_account.provider IS '소셜 로그인 제공자';
COMMENT ON COLUMN member_social_account.provider_user_id IS '제공자 회원번호';
COMMENT ON COLUMN member_social_account.created_at IS '생성 시각';

COMMENT ON TABLE member_terms_agreement IS '회원 약관 동의';
COMMENT ON COLUMN member_terms_agreement.member_terms_agreement_id IS '약관 동의 ID';
COMMENT ON COLUMN member_terms_agreement.member_id IS '회원 ID';
COMMENT ON COLUMN member_terms_agreement.terms_type IS '약관 종류';
COMMENT ON COLUMN member_terms_agreement.terms_version IS '약관 버전';
COMMENT ON COLUMN member_terms_agreement.agreed_at IS '동의 시각';

COMMENT ON TABLE member_login_history IS '회원 로그인 이력';
COMMENT ON COLUMN member_login_history.member_login_history_id IS '로그인 이력 ID';
COMMENT ON COLUMN member_login_history.member_id IS '회원 ID';
COMMENT ON COLUMN member_login_history.provider IS '소셜 로그인 제공자';
COMMENT ON COLUMN member_login_history.ip_address IS '접속 IP';
COMMENT ON COLUMN member_login_history.user_agent IS '접속 기기 정보(User-Agent)';
COMMENT ON COLUMN member_login_history.logged_in_at IS '로그인 시각';
