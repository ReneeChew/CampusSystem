package com.example.campussystem.Data

import com.example.campussystem.Model.Profile

/** All app accounts, including demos, use the database account RPCs. */
object AuthRepository {
    fun currentUserId(): String? = RegisteredAccountRepository.currentId()
    fun currentEmail(): String = RegisteredAccountRepository.currentEmail()
    fun isAdmin(): Boolean = RegisteredAccountRepository.isAdmin()
    fun isDemoAccount(): Boolean = RegisteredAccountRepository.isDemo()

    suspend fun register(name: String, email: String, password: String) {
        RegisteredAccountRepository.register(name, email, password)
    }

    suspend fun signIn(email: String, password: String) {
        RegisteredAccountRepository.signIn(email, password)
    }

    suspend fun demoLogin(isAdmin: Boolean) {
        RegisteredAccountRepository.demoLogin(isAdmin)
    }

    suspend fun getProfile(userId: String): Profile = RegisteredAccountRepository.getProfile()

    suspend fun updateProfile(userId: String, name: String, newEmail: String): Boolean {
        RegisteredAccountRepository.updateProfile(name, newEmail)
        return false
    }

    suspend fun uploadAvatar(userId: String, jpegBytes: ByteArray) {
        RegisteredAccountRepository.uploadAvatar(jpegBytes)
    }

    suspend fun downloadAvatar(path: String): ByteArray =
        RegisteredAccountRepository.downloadAvatar()

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        RegisteredAccountRepository.changePassword(currentPassword, newPassword)
    }

    suspend fun signOut() {
        RegisteredAccountRepository.signOut()
    }

    suspend fun deleteOwnAccount() {
        check(!isDemoAccount()) { "Demo accounts cannot be deleted." }
        RegisteredAccountRepository.deleteAccount()
    }
}
