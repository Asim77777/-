# sherpa-onnx Kotlin API (third-party, unmodified)

These files are copied unchanged from sherpa-onnx 2.0.4 (Apache License 2.0, see LICENSE),
directory `sherpa-onnx/kotlin-api/` of the source package
`sherpa_onnx-2.0.4.tar.gz` on PyPI
(sha256 87e02983232e28a948dd5adb75f9bc042645573c73ecb9d8342b259545fd1d00).
Project: https://github.com/k2-fsa/sherpa-onnx

Only the classes the keyword spotter needs are included. The native libraries
(`libsherpa-onnx-jni.so` and its dependencies, arm64-v8a) come from the matching
`sherpa-onnx-2.0.4.aar` and are added by CI, after a SHA-256 check
(see `.github/workflows/avshishi-android.yml` and `avshishi/tools/sherpa/fetch.sh`).
The package name and field names must stay as they are: the native code looks them up by name.

SHA-256 of the copied files:

```
829c7adc4db1324f21b9a9cbf5bf10eacf759714fe50956f48317c1ffef044f6  FeatureConfig.kt
fe926b6413f4d87e67c41feb21b8363923a67cbd3a5eb687b76390a5f1f7db60  HomophoneReplacerConfig.kt
139cea9c5be2a25f725e88ab752487193e79487cf3671329cfc2d21026a6c2ec  KaldiModelConfig.kt
6d8387534b942a979424a1d6721fd285f85df8bfca0ea392860f11fe06f31d06  KeywordSpotter.kt
f2ec5412d4b7f6420dbba32c3e487dc1b7376b4c3dddb8bcf49d3e427e92ec24  OnlineRecognizer.kt
6b9f8de317e6a0bb51f0f29d940617b781cb31b190e1c725dd438231836c06ab  OnlineStream.kt
d151a51a3e468bd4e830f833ce1eb5d7b9326e55273fe058c0b7b89b69318569  QnnConfig.kt
```
