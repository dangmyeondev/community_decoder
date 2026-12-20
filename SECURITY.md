# 보안 정책

## 지원 버전

| 버전 | 지원 |
|---|---|
| 2.1.x | ✅ |
| 2.0.x 이하 | ❌ |

## 취약점 제보

공개 이슈에 실제 비밀번호, 암호화 키, 토큰, 서명 키, `local.properties` 내용을
절대 올리지 마세요.

가능하면 GitHub의 비공개 취약점 제보를 사용해 주세요:

<https://github.com/dangmyeondev/community_decoder/security/advisories/new>

비공개 제보가 어렵다면 재현에 필요한 최소 정보만 담아 공개 이슈를 열어 주세요.
민감한 값은 `<redacted>`로 가리고, 이미 노출된 비밀번호·키는 즉시 교체하세요.

## 범위

- Secure Encoder 호환 토큰 처리(`SecureTokenCrypto`)
- 저장된 키 보관(`SavedKeyStore`, Android Keystore)
- 백업/내보내기에서의 민감 데이터 제외
- `ACTION_PROCESS_TEXT`, 위젯, 퀵타일 진입점
- Base64 판별/연쇄 해독 및 입력 크기 제한

앱은 `INTERNET` 권한을 사용하지 않으며 모든 처리는 기기 안에서 이루어집니다.

## 알려진 제약

- 저장된 키는 Android Keystore에 묶여 있어 앱 삭제 또는 Keystore 초기화 후 복구할 수 없습니다.
- Argon2id는 의도적으로 느리며, 저장된 키가 많을수록 순차 시도 시간이 길어집니다.
