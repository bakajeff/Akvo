package com.probablyworks.Akvo.domain.service

import java.util.UUID

interface IdGenerator {
    fun newId(): UUID
}
