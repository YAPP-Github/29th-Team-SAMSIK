package com.samsik.global.entity

import jakarta.persistence.Column
import jakarta.persistence.MappedSuperclass
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.time.Instant

/**
 * 생성 시각과 수정 시각. 만든 뒤에도 값이 바뀌는 엔티티만 상속한다.
 * Spring Data Auditing은 JPA가 꺼진 `dev,nodb`에서 기동에 실패해 Hibernate 어노테이션을 쓴다.
 */
@MappedSuperclass
abstract class BaseTimeEntity {
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    lateinit var createdAt: Instant
        protected set

    @UpdateTimestamp
    @Column(nullable = false)
    lateinit var updatedAt: Instant
        protected set
}
