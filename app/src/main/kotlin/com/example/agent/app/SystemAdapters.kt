package com.example.agent.app

import com.example.agent.application.IdGenerator
import com.example.agent.application.TimeProvider
import java.util.UUID

class UuidIdGenerator : IdGenerator {
    override fun next(): String = UUID.randomUUID().toString()
}

class SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
