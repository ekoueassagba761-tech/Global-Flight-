package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    GET,
    LIST,
    WRITE
}

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
) {
    val user = Firebase.auth.currentUser
    val payload = buildString {
        append("{")
        append("\"error\":\"${error.message?.replace("\"", "'") ?: "Unknown Firestore error"}\",")
        append("\"operationType\":\"${operationType.name.lowercase()}\",")
        append("\"path\":\"${path ?: ""}\",")
        append("\"userId\":\"${user?.uid ?: ""}\"")
        append("}")
    }
    Log.e("FirestoreError", "Firestore Operation Failed [$operationType] on $path: $payload", error)
}
