package com.znk.offvocal.data.models

data class ModelFileSpec(
    val fileName: String,
    val url: String,
    val expectedSha256: String,
    val minExpectedBytes: Long
)

/** Verified Spleeter 2-stems FP16 catalog matching the sibling offvocal extension. */
object ModelCatalog {
    const val MODEL_SAMPLE_RATE = 44100
    const val SPLEETER_N_FFT = 4096
    const val SPLEETER_HOP_LENGTH = 1024
    const val SPLEETER_DIM_F = 1024
    const val SPLEETER_DIM_T = 512

    val ALLOWED_HOSTS: Set<String> = setOf("huggingface.co")

    val SPLEETER_ACCOMPANIMENT = ModelFileSpec(
        fileName = "spleeter_2stems_accompaniment.fp16.onnx",
        url = "https://huggingface.co/csukuangfj/sherpa-onnx-spleeter-2stems-fp16/resolve/main/accompaniment.fp16.onnx",
        expectedSha256 = "d14cea55793cc531a5875f5f4da08207d1c5ab9292e8e0099a104eecb014fcc0",
        minExpectedBytes = 18_000_000L
    )

    val SPLEETER_VOCALS = ModelFileSpec(
        fileName = "spleeter_2stems_vocals.fp16.onnx",
        url = "https://huggingface.co/csukuangfj/sherpa-onnx-spleeter-2stems-fp16/resolve/main/vocals.fp16.onnx",
        expectedSha256 = "24cef84aedcd1fe87c0b743ef3370ad34dc1fabf6c9014d6128a75a538c7b668",
        minExpectedBytes = 18_000_000L
    )

    val REQUIRED_FILES: List<ModelFileSpec> = listOf(SPLEETER_ACCOMPANIMENT, SPLEETER_VOCALS)
}
