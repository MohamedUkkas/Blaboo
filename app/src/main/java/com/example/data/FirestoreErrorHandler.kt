package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyFirestoreMessage(error: Throwable?, fallback: String = "Something went wrong. Please try again."): String {
    val firestoreError = error?.let { err ->
        generateSequence(err) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    }
    val msg = firestoreError?.message ?: error?.message ?: ""
    return when {
        msg.contains("Quota exceeded", ignoreCase = true) ->
            "Daily database quota reached. Quota resets tomorrow — please check back soon."
        firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied for this action. Make sure you're signed in and try again."
        firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "You appear to be offline. Changes will sync when you reconnect."
        firestoreError?.code == FirebaseFirestoreException.Code.NOT_FOUND ->
            "That profile or item could not be found."
        msg.isNotBlank() -> msg
        else -> fallback
    }
}
