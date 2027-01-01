package com.samsik.domain.member.repository

import com.samsik.domain.member.entity.MemberLoginHistory
import org.springframework.data.jpa.repository.JpaRepository

interface MemberLoginHistoryRepository : JpaRepository<MemberLoginHistory, Long>
