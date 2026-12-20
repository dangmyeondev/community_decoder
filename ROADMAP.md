# 로드맵

## 완료
- Base64 디코딩/인코딩/줄 단위 일괄 변환
- Base64·암호화 토큰 자동 판별 및 저장된 키 순차 시도
- Secure Encoder 호환 Argon2id + XChaCha20-Poly1305 암호화/복호화
- Android Keystore 기반 저장된 키 목록
- SQLite 히스토리: 핀, 검색·필터·정렬, 스와이프 삭제, JSON 백업/복원
- Material 3 Expressive UI, 다크/다이내믹 테마, 적응형 내비게이션
- `ACTION_PROCESS_TEXT`, 위젯, 퀵타일

## 다음
- 저장된 키의 용도별 그룹/메모와 선택적 내보내기(명시적 동의 + 재암호화)
- 공유/빠른 해독 진입점에도 자동 판별 적용
- 실기기 계측 테스트(암호화·Keystore 저장 경로)
- 접근성·큰 글꼴·가로 화면 점검

## 비범위
- 서버, 계정, 광고, 트래픽 분석
- `INTERNET` 권한 또는 네트워크 의존 기능
