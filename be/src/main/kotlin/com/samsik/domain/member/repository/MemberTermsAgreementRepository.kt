package com.samsik.domain.member.repository

import com.samsik.domain.member.entity.MemberTermsAgreement
import org.springframework.data.jpa.repository.JpaRepository

interface MemberTermsAgreementRepository : JpaRepository<MemberTermsAgreement, Long>
