# Bamti Library (두로보) 작업 기록

## 2026-11-29 KST · 밤티 · 작업 인수인계

- 브랜치: main. 기준 HEAD: 5618eabcb037055e2eee5c50f3eb8891d0975935.
- 승인 및 변경: 로컬 인수인계 문서와 Cursor 자동 읽기 규칙만 추가 또는 보완. 기존 앱 코드와 작업 내용 유지.
- 검증 범위: 로컬 Git 루트와 브랜치 확인. 앱 실행·빌드·배포·에디터 간 실제 작업 전환은 하지 않음.
- 다음 할 일: 다음 에이전트에서 같은 Git 폴더를 열고 이 기록과 현재 파일 상태를 대조.

## 2026-11-29 KST · 밤티 · 로컬 커밋 인수인계 규칙

- 작업 브랜치: main. 시작 기준 HEAD: 5618eabcb037055e2eee5c50f3eb8891d0975935.
- 승인 범위·변경: 프로젝트 작업 지침과 Cursor 자동 적용 규칙을 맞추고, 작업 종료 시 승인 파일과 WORKLOG.md만 로컬 커밋. 기존 앱 코드 및 데이터 유지.
- 검증 범위: 지침·Cursor 규칙 및 Git 파일 목록. 앱 실행·빌드·푸시·병합·배포 없음.
- 다음 할 일: 같은 Git 폴더에서 다음 승인 작업을 마친 뒤 작업 기록과 승인 파일만 로컬 커밋됐는지 확인.

## 2026-12-01 KST · Codex · 기기별 최근 도서

- main, 시작 HEAD 5618eabcb037055e2eee5c50f3eb8891d0975935. 승인 범위는 이 기기에서 직접 연 책 기준으로 카드 표시 및 인식 누락 점검.
- ShelfActivity.java, MillieMetadataService.java, BookAuthorLookup.java, home_strings.xml, README.md 수정. 계정 위젯용 RecentBook.java 제거. 기기에서 확인한 책과 연결된 수동 수정값을 사용하고, 접근성의 숨은 중복 제목 노드와 화면 전환을 처리.
- 기존 release 리소스 심볼과 SDK 35로 Java 소스 컴파일 성공(외부 annotation 경고 1건), 리소스 XML 파싱 및 diff 검사 통과. ADB 목록에 기기가 없어 현재 인식 실패 원인 및 기기 간 회귀는 미검증. APK 빌드·설치·배포 없음.
- Git 작성자 미설정 및 기존 미추적 작업 기록으로 로컬 커밋 없음. 다음 확인은 두 기기에서 서로 다른 책을 연 뒤 각 홈 카드가 각 기기의 책을 유지하는지 검증.

## 2026-12-01 KST · Codex · 2.4 배포 준비

- main, 시작 HEAD 5618eabcb037055e2eee5c50f3eb8891d0975935. 승인받은 저장소 로컬 작성자 설정 후 2.4 소스 7개 파일을 51682582e2a4cc1284b8f9b2864914ff1e4287c5 에 커밋. 기존 인수인계 변경은 별도 보존.
- 사전 확인: 코드 40, 기기 KronoA 코드 38, ADB 연결 정상. 스테이징 diff 검사 통과. 빌드·설치·공개 릴리스 전.
- 다음 작업: 해당 SHA와 실행 범위에 대한 배포 승인 확인.

## 2026-12-01 KST · Codex · 2.4 배포 완료

- main 51682582e2a4cc1284b8f9b2864914ff1e4287c5. 승인 범위: 정식 빌드·서명, KronoA 업데이트 설치, 공개 GitHub 최신 릴리스. 기존 설치와 서명 일치, 2.2에서 2.4(40)로 업데이트 성공. 홈 제목·저자·달력 표시 및 도서 정보 서비스 활성 설정 확인. 두 기기에서 공유 계정을 번갈아 읽는 시나리오는 미실행.
- 릴리스 463538626: https://github.com/gy7604/KronoShelf-APK/releases/tag/v40. 비로그인 최신 API와 APK 다운로드 SHA-256 5A19C82296C175052A921ABEB2AA8413415CCE3AA3E67BBAB899DB7609152E3B 확인. 로컬 정식 APK 2.3·2.4 보관.
- 다음 확인: 두 기기에서 각자 다른 책을 열었을 때 홈 카드 유지 여부.

## 2026-12-19 KST · Antigravity · 인수인계 문서 커밋·푸시

- main, 시작 HEAD 51682582e2a4cc1284b8f9b2864914ff1e4287c5. 승인 범위: 로컬 미커밋 인수인계 문서(AGENTS.md, PROJECT.md, WORKLOG.md, DEPLOY.md) 커밋 및 `origin/main` 푸시.
- 변경 파일: AGENTS.md(인수인계·배포 승인 가이드 추가분), PROJECT.md, WORKLOG.md, DEPLOY.md (`.cursor/` 미추적 유지, 앱 소스 및 릴리스 산출물 변경 없음).
- 검증: `git diff` 및 스테이징 목록 확인, 워크플로 자동 트리거 없음 확인. 앱 빌드·테스트·실기기 확인은 미실행.
- 다음 할 일: 두 기기에서 각자 다른 책을 열었을 때 홈 카드가 유지되는지 확인.

## 2026-12-19 05:13 KST · Antigravity · 상단바 블루투스 배터리 표시 구현

- main, 시작 HEAD `0a65b37698571f498333ee337051b0feb9910f6f`. 승인 범위: `Bamti Library (KronoShelf)` 상단바에 연결된 블루투스 기기 1대의 단축 이름 + 배터리 `%` 표시(미지원 기기 숨김) 로컬 구현 및 빌드 검증(배포·서명·설치·원격 푸시 제외).
- 변경 파일: `src/main/AndroidManifest.xml`(`BLUETOOTH` maxSdk 30, `BLUETOOTH_CONNECT` 추가), `src/main/java/kr/krono/shelf/BluetoothBattery.java`(신규: `BATTERY_LEVEL_CHANGED`·`BluetoothHeadset` 벤더 이벤트·BLE GATT `0x180F/0x2A19` 1회 조회·단축 이름 포맷), `src/main/res/layout/shelf_home.xml`(`bt_battery_status` 단일 `TextView` 추가), `src/main/java/kr/krono/shelf/ShelfActivity.java`(생명주기 연동 및 시계 메뉴 `블루투스 배터리 표시` 권한 요청 항목 추가).
- 검증: Gradle 8.11.1 + Android SDK 35 `assembleRelease --offline` 통과(R8·리소스 축소·`lintVitalRelease` 포함), `BluetoothBattery` 순수 로직(`shortName`/`formatLabel`/`parseVendorBattery`) `java -ea` 16개 assert 통과. 실기기(Krono) 블루투스 연결 테스트 및 정식 서명·설치·릴리스 배포는 미실행.
- 다음 할 일: 사용자 승인 시 버전 2.5(41) 올림·서명(`package-release.ps1`)·Krono 설치 및 실기기 블루투스 기기(페이지 터너/이어폰) 배터리 표시 확인.

## 2026-12-19 05:18 KST · Antigravity · 2.5 (v41) 배포 완료

- main `1f76ea1082766ffd3e22f3212c6af065021bc3d8` (`715240f` 포함). 승인 범위: `build.gradle` `2.5 (41)` 상향·커밋, `assembleRelease --offline` 빌드, `package-release.ps1` 서명·검증, `origin/main` 푸시, GitHub 공개 릴리스 `v41` (`KronoShelf.apk`) 게시 및 게시 후 검증(ADB 기기 설치 제외).
- 서명·보관: 인증서 SHA-256 `9b76be478ce899ab17caba5282606b08d7f6feba074a94e9790017db2b77a69d` 검증 통과, `BamtiLibrary-2.5.apk` (347,138 bytes, SHA-256 `ABBF3E586327125B3509F66ED16A9A37951B92866AB1E7658B32A632A9F5CA62`). 로컬에 직전 `2.4`와 최신 `2.5` 보관.
- 릴리스 `488426289`: https://github.com/gy7604/KronoShelf-APK/releases/tag/v41 . 비로그인 `releases/latest` API 조회(`v41`, `Bamti Library 2.5`) 및 다운로드 `KronoShelf.apk` SHA-256 일치 확인 완료. 직전 되돌릴 기준은 `v40` (`2.4`, `5168258`).
- 미실행: Krono 실기기 앱 내 원격 업데이트 설치 및 블루투스 기기 배터리 표시 실확인.
- 다음 할 일: Krono 시계 메뉴 → `업데이트 확인`으로 `2.5` 설치 후, 시계 메뉴 → `블루투스 배터리 표시` 권한 허용 및 실기기 표시 확인.

## 2026-12-19 05:50 KST · Antigravity · 2.6 (v42) 블루투스 아이콘 + % 표시 배포

- main, 시작 HEAD `51ae09a` (원격 기준 `1f76ea1`). 승인 범위: 상단바 블루투스 배터리를 `[BT 아이콘] 80%` 형태로 변경, `build.gradle` `2.6 (42)` 상향, 빌드·서명(`package-release.ps1`), `origin/main` 푸시 및 GitHub 공개 릴리스 `v42` (`KronoShelf.apk`) 게시.
- 변경 파일: `src/main/res/drawable/ic_bluetooth.xml`(신규 20dp 단색 `#000000` 벡터), `src/main/res/layout/shelf_home.xml`(`bt_battery_group` 내 아이콘+숫자 배치), `src/main/java/kr/krono/shelf/BluetoothBattery.java`(`formatLabel(int)`로 `%`만 표시, 접근성/시계 메뉴 토스트용 `description()` 추가), `src/main/java/kr/krono/shelf/ShelfActivity.java`, `build.gradle`.
- 서명·보관: `BamtiLibrary-2.6.apk` (SHA-256 `D580380273841978FB270E77B803E07FD96C58AE213786C7277DB9E7D40E2BEA`), 인증서 검증 통과. 직전 `2.5`와 최신 `2.6` 보관.
- 검증: Gradle 8.11.1 + SDK 35 `assembleRelease --offline` 통과(R8·`lintVitalRelease`), `BluetoothBattery` 로직 `java -ea` 11개 assert 통과. 실기기(Krono) 업데이트 설치 및 아이콘+% 표시 실확인은 미실행.
- 다음 할 일: Krono 시계 메뉴 → `업데이트 확인`으로 `2.6` 설치 후 상단바 블루투스 아이콘 + `%` 표시 확인.

## 2026-12-19 06:04 KST · Antigravity · 2.6 (v42) 실기기 정상 확인 및 인수인계 완료

- main, 기준 HEAD `83588c228358a1bf191b323f26a07d096c0e5308` (`origin/main` 최신 반영 완료, `.cursor/` 미추적 유지).
- 실기기 확인: 사용자가 Krono에서 `Bamti Library 2.6 (v42)` 원격 업데이트 설치 및 상단바 블루투스 아이콘 + `%` 표시 정상 동작 확인.
- 승인 범위: 최신 소스 Git 상태 확인·동기화 및 인수인계 문서(`WORKLOG.md`, `WorkHandoff`, 옵시디언 로그) 갱신.
- 다음 할 일: 기존 이월 항목(두 기기 홈 카드 유지 확인) 필요 시 진행.


## 2026-12-30 15:38 KST · Codex · Canonical source synchronization
- Basis: `C:\DEV\CodexApps\durobo` / `codex/canonical-source` / starting `7ab300bf1e9f7438e76cc93153f4f17a6476b8cb`.
- Scope: authorized local/GitHub source integration and verification; no duplicate folders deleted, no releases or deployments.
- Completed: latest source retained, canonical coordinates and local-only exclusions recorded.
- Validation: Application source unchanged; source-coordinate and Git checks passed.
- Remote: source push and exact-commit verification are recorded in WorkHandoff and the final synchronization report.
- Remaining: optional feature branches, local data, older folders and stashes remain preserved.
