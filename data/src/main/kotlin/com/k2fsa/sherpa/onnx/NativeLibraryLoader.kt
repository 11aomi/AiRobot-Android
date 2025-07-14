package com.k2fsa.sherpa.onnx

import android.util.Log

object NativeLibraryLoader {
    private const val TAG = "NativeLibraryLoader"

    fun loadLibraries() {
        try {
            // Load libraries in order of dependency
            System.loadLibrary("onnxruntime")
            Log.i(TAG, "Successfully loaded onnxruntime library")

            System.loadLibrary("onnxruntime4j_jni")
            Log.i(TAG, "Successfully loaded onnxruntime4j_jni library")

            System.loadLibrary("sherpa-onnx-jni")
            Log.i(TAG, "Successfully loaded sherpa-onnx-jni library")
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "Failed to load native libraries: ${e.message}")
            throw e
        }
    }
}
