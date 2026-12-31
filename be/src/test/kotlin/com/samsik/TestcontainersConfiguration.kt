package com.samsik

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.testcontainers.containers.GenericContainer
import org.testcontainers.postgresql.PostgreSQLContainer

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {
    @Bean
    @ServiceConnection
    fun postgres(): PostgreSQLContainer = SharedPostgres

    @Bean
    @ServiceConnection(name = "redis")
    fun redis(): GenericContainer<*> = SharedRedis

    // JVM당 하나를 모든 컨텍스트가 공유한다. 컨텍스트가 닫혀도 유지하고 JVM 종료 시 Ryuk가 제거한다.
    // 캐시된 컨텍스트마다 커넥션 풀이 있어 기본 max_connections(100)를 넘지 않도록 올린다.
    private object SharedPostgres : PostgreSQLContainer("postgres:18.7-alpine") {
        init {
            withCommand("postgres", "-c", "max_connections=500")
        }

        override fun stop() = Unit
    }

    private object SharedRedis : GenericContainer<SharedRedis>("redis:7.4-alpine") {
        init {
            withExposedPorts(6379)
        }

        override fun stop() = Unit
    }
}
