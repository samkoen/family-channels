package com.familychannels.domain.usecase

import com.familychannels.domain.repo.FamilyRepository

class LeaveSessionUseCase(private val repo: FamilyRepository) {
    suspend operator fun invoke() {
        repo.leave()
    }
}
