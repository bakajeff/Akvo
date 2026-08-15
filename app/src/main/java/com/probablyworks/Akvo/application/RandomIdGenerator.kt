package com.probablyworks.Akvo.application

import com.probablyworks.Akvo.domain.service.IdGenerator
import java.util.UUID

class RandomIdGenerator : IdGenerator {
    override fun newId(): UUID = UUID.randomUUID()
}
