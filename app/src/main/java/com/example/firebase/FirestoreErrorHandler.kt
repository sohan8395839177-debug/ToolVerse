package com.example.firebase

import android.util.Log

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(error: Exception, operationType: OperationType, path: String) {
    Log.e("ToolVerseFirestore", "Firestore ${operationType.name} error at $path: ${error.message}", error)
}
