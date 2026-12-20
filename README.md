# BASE64 Tools

Base64 변환과 암호화를 한 앱에서 처리하는 **100% 오프라인** Android 도구입니다.
`INTERNET` 권한 없이 동작하며, 계정·광고·분석 도구를 사용하지 않습니다.

- 저장소: <https://github.com/dangmyeondev/community_decoder>
- 패키지: `com.example.base64decode` · 버전 2.1 (`versionCode 3`)
- 지원: Android 7.0(API 24) 이상 · `minSdk 24` / `targetSdk 36`

## 스크린샷

| | |
|---|---|
| <img src="docs/screenshots/01-guide.png" width="260" alt="홈"> | <img src="docs/screenshots/02-convert-decode.png" width="260" alt="Base64 디코딩"> |
| <img src="docs/screenshots/03-convert-encode.png" width="260" alt="Base64 인코딩"> | <img src="docs/screenshots/04-auto.png" width="260" alt="자동 해독"> |
| <img src="docs/screenshots/05-crypto-encrypt.png" width="260" alt="암호화"> | <img src="docs/screenshots/06-crypto-decrypt.png" width="260" alt="복호화"> |
| <img src="docs/screenshots/07-history.png" width="260" alt="히스토리"> | <img src="docs/screenshots/08-settings.png" width="260" alt="설정"> |
| <img src="docs/screenshots/09-about.png" width="260" alt="정보"> | <img src="docs/screenshots/10-license.png" width="260" alt="오픈소스 라이선스"> |

## 주요 기능

### 홈
- 빠른 작업 타일과 사용법 애니메이션
- Base64를 붙여넣으면 즉시 해독하는 빠른 해독 체험

### 변환
- **디코딩**: 엄격한 Base64 판별, 이중·삼중 인코딩 자동 연쇄 해독(최대 ×3), URL-safe 지원
- **인코딩**: 평문 → Base64, URL-safe(`-_`) 옵션, 파일 열기
- **일괄**: 줄 단위로 최대 50건을 한 번에 인코딩/디코딩
- **자동**: 입력이 Base64인지 암호화 토큰인지 판별
  - 암호화 토큰이고 저장된 키가 있으면 키를 차례로 자동 시도
  - 키로 풀리지 않으면 말이 되는 Base64 결과로 자동 대체 해석

### 암호화
- Secure Encoder와 호환되는 **Argon2id + XChaCha20-Poly1305** 암호화/복호화
- 표준(64 MiB) / 호환(19 MiB) Argon2id 프로필 선택
- 공유용 토큰(키릴 유사문자 난독화)과 표준 토큰 모두 지원
- **저장된 키 목록**: 비밀번호를 여러 개 저장하고, 비밀번호 입력 없이 저장된 키들을 순서대로 시도
- 키는 이 기기의 Android Keystore로 감싼 AES-GCM으로 저장되며, 화면에는 이름만 표시

### 히스토리
- SQLite 기반 해독 기록, 핀 고정, 필터·검색·정렬
- 스와이프 삭제와 실행 취소
- JSON 내보내기/가져오기(백업·복원)

### 설정
- 시스템/라이트/다크 테마, Material You 다이내믹 컬러
- 히스토리 자동 저장 ON/OFF, 전체 삭제
- 백업/복원, 자동 복사 규칙
- 정보 화면: 버전, 오픈소스 라이선스

### 시스템 연동
- 텍스트 선택 툴바의 `ACTION_PROCESS_TEXT` 진입점(오버레이·접근성·클립보드 리스너 불필요)
- 마지막 해독 결과 위젯
- 빠른 설정 퀵타일

## 암호화 방식

토큰 형식은 Secure Encoder(`https://securencode.hidencode.workers.dev/`)와 호환됩니다.
이 프로젝트는 해당 서비스의 공식 앱이 아닙니다.

- 비밀번호는 NFC 정규화 후 UTF-8로 사용
- `Argon2id`로 32바이트 키 유도 (2회 반복)
  - 표준: 64 MiB · salt 마지막 비트 `0`
  - 호환: 19 MiB · salt 마지막 비트 `1`
- `XChaCha20-Poly1305-IETF` (AAD 없음, nonce 24바이트)
- 토큰 = Base64url(무패딩) `salt(16) || nonce(24) || ciphertext+tag(16)`
- 평문 최대 1,000,000 UTF-8 바이트
- 공유 토큰은 일부 영문자(`a c e o p x y`)를 키릴 유사문자로 바꾸며, 복호화 시 자동 정규화

**중요**: Argon2id는 의도적으로 느립니다. 저장된 키가 많을수록 자동 시도에 시간이 걸릴 수 있습니다.

## 개인정보와 보안

- `INTERNET` 권한을 선언하지 않으며, 서버·계정·광고·트래픽 분석이 없습니다.
- 평문, 비밀번호, 복호화 결과는 히스토리에 저장하지 않습니다.
- 저장된 키는 Android Keystore 기반 AES-GCM으로 암호화됩니다.
  - 키 목록은 클라우드 백업, 기기 이전, JSON 내보내기에 포함되지 않습니다.
  - 앱을 삭제하거나 Keystore가 초기화되면 저장된 키는 복구할 수 없습니다.
- 해독 기록(SQLite)과 자동 복사 규칙도 자동 백업에서 제외됩니다. 기기 간 이동은 앱의 JSON 백업/복원을 사용하세요.
- 취약점 제보는 [SECURITY.md](SECURITY.md)를 참고하세요.

## 빌드

### Termux (Android)

```bash
git clone https://github.com/dangmyeondev/community_decoder.git
cd community_decoder
bash scripts/termux-build.sh setup   # JDK 17, aapt2, Android SDK 준비
bash scripts/termux-build.sh debug   # app/build/outputs/apk/debug/app-debug.apk
bash scripts/termux-build.sh copy-debug  # ~/storage/downloads/base64tools.apk
```

Termux에서는 glibc용 aapt2 대신 Termux의 aapt2를 사용해야 하므로 `scripts/termux-build.sh`가
`-Pandroid.aapt2FromMavenOverride="$(command -v aapt2)"`를 자동으로 전달합니다.

### 데스크톱 / CI

JDK 17, Android SDK Platform 36, Build Tools 36.0.0이 필요합니다.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

릴리스 서명은 `local.properties` 또는 환경변수로만 설정합니다.
`RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` 값은
절대 저장소에 커밋하지 마세요.

### 테스트와 스크린샷

```bash
./gradlew testDebugUnitTest
# 스크린샷 갱신 (Robolectric 네이티브 그래픽 필요)
./gradlew recordRoborazziDebug -Pscreenshots
```

스크린샷 테스트는 기본 단위 테스트에서 제외됩니다. 결과 이미지는 `docs/screenshots/`에 저장됩니다.

## 기술 스택

- Kotlin 2.1.21 · AGP 8.10.0 · Gradle 8.11.1 · JDK 17
- Jetpack Compose (BOM alpha 2025.06.02) · Material 3 Expressive
- ZXing core 3.5.3 (QR)
- Lazysodium Android 5.1.0 + JNA 5.12.1 (libsodium)

## 프로젝트 구조

```text
app/src/main/java/com/example/base64decode/
  MainActivity.kt          # 5개 탭 및 적응형 내비게이션
  ConvertTab.kt            # 디코딩 / 인코딩 / 일괄
  AutoTab.kt               # Base64·암호화 토큰 자동 판별 + 키 브루트포스
  CryptoTab.kt             # Argon2id + XChaCha20 암호화 / 복호화
  SecureTokenCrypto.kt     # Secure Encoder 호환 토큰 구현
  SavedKeyStore.kt         # Keystore 기반 저장 키
  KeyBruteforce.kt         # 저장된 키 순차 시도
  HistoryStore.kt          # SQLite 히스토리
  HistoryTab.kt            # 히스토리 UI
  SettingsTab.kt           # 설정
  GuideTab.kt              # 홈
scripts/termux-build.sh    # Termux 빌드 도우미
docs/screenshots/          # README 스크린샷
```

## 라이선스

이 프로젝트는 [Apache License 2.0](LICENSE)으로 배포됩니다.
서드파티 라이브러리의 라이선스 고지는 앱의 **정보 → 오픈소스 라이선스** 화면과
`app/src/main/assets/`에 포함되어 있습니다.
