package com.probablyworks.Akvo.testutil

import com.probablyworks.Akvo.domain.service.IdGenerator
import java.util.UUID

class FixedIdGenerator(private val id: UUID) : IdGenerator {
    override fun newId(): UUID = id
}
