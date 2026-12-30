> Current source coordinates: [SOURCE_SYNC.md](SOURCE_SYNC.md). Historical branch/version notes below remain history; preserve all existing approval and data-protection rules.

# Bamti Library 작업 인수인계

## 시작점

- 개발 폴더는 `C:\DEV\CodexApps\durobo`, 원격은 `gy7604/KronoShelf-APK`, 기준 브랜치는 `main`이다. 사용자가 이전에 공유한 OneDrive의 Antigravity 프로젝트는 디자인 참고용이다.
- 새 코딩 채팅에서는 설치된 Ponytail 스킬을 Full 모드로 적용한다. 이 PC의 스킬은 `~/.agents/skills/ponytail/SKILL.md`에 있다.
- 2026-11-29 기준 앱 이름은 Bamti Library, 패키지는 `kr.krono.shelf`, 버전은 2.3(39)이다. 이후 작업에서는 build.gradle, Git 상태, 설치 기기 버전을 다시 확인한다.

## 버전 규칙

Bamti Library의 1.3(versionCode 29, GitHub 태그 v29)부터 이 규칙을 적용한다. 이후 표시 버전은 소수점 아래 한 자리로 유지하고, 수정사항을 배포할 때마다 1.4, 1.5처럼 0.1씩 올린다. Android versionCode는 배포마다 1씩 올린다.

## 홈 화면과 코드

| 위치 | 동작과 유지할 사항 |
| --- | --- |
| src/main/res/layout/shelf_home.xml, ShelfActivity.java | 상단 시계·상태 아이콘, 중앙 정렬한 오늘 독서 시간, 창 너비와 남는 높이에 맞춰 배치하는 책 카드, 월간 달력, 한 줄의 즐겨찾기 4개. 전체 앱은 시계 메뉴로 연다. 화면에 편집 버튼이나 즐겨찾기 제목을 추가하지 않는다. |
| BookCard.java, ShelfActivity.java | 카드 어느 곳이든 2초간 눌러 표지·제목·저자·독서 앱을 편집한다. 책별 수정값은 로컬에 저장한다. 홈은 다이얼 회전·누름을 무시한다. 전체 앱에서 다이얼 회전으로 항목을 선택하고, 전체 앱의 페이지 경계에서 다음 페이지로 넘어간다. |
| RecentBook.java | 밀리의서재 일반판 최근 책 위젯을 연결한다. 위젯의 표지·텍스트와 기존 책별 저장값을 처리한다. 1.3부터 OCR 엔진을 포함하지 않는다. 새 책의 표지만 제공되면 제목 입력이 필요하다. 정상 제목을 탭하면 위젯의 책 열기 동작을 호출한다. 위젯이 실제 본문까지 열지는 밀리 앱의 동작에 달려 있다. |
| BookAuthorLookup.java | 저자 정보와 기존 저장값이 없으면 교보문고에 책 제목을 보내 검색한다. 제목을 대조하고 다른 저자 후보가 있으면 자동 입력을 보류한다. 수동 입력을 우선하며 결과는 기기에 캐시한다. 사이트 구조가 바뀌면 파서 검증이 필요하다. |
| ReadingTime.java, ReadingCalendar.java | 사용 정보 접근을 사용자가 허용하면 연결 목록에 있는 앱의 알려진 본문 Activity가 화면에 열린 시간을 계산한다. 화면 꺼짐·잠금을 제외하고 자정 경계를 분리한다. 최근 8일간 조회 가능한 이벤트에서 읽은 날짜를 기기에 누적한다. 실제 시선이나 페이지 진행률은 측정하지 않는다. |
| ShelfUpdate.java | v숫자 태그와 KronoShelf.apk 자산명을 사용한다. 공개 저장소의 최신 릴리스와 APK를 인증 없이 조회한다. |

1.4부터 시계 메뉴의 선택 기능인 도서 정보 연결에서 사용자가 접근성 서비스를 켤 수 있다. 1.6부터 ReaderLinks에 정의된 지원 앱 중 사용자가 선택한 패키지의 도서 메타데이터를 처리한다. 읽은 날 팝오버의 제목은 reading_calendar의 books-날짜 항목에 기록한다. 화면 캡처 및 제스처 권한은 사용하지 않는다. 비행기 즐겨찾기는 시스템 설정을 열며, 시스템 상태를 직접 바꾸지 않는다. 사용자의 기본 홈 선택과 앱 데이터를 보존한다.

## 빌드와 설치 (Windows PowerShell)

최소 Android 9(API 28), 타깃 Android 15(API 35)다. Gradle 래퍼는 포함되지 않는다. Gradle 8.11.1, Android SDK Platform 35, Build Tools 35.0.0 및 AGP 8.9.2와 호환되는 JDK(17 이상)를 사용한다. 이 PC의 기존 도구는 아래와 같이 선택한다. 새 PC는 해당 버전의 도구를 준비하고 경로를 맞춘다.

```powershell
$base = "$env:LOCALAPPDATA/CodexAndroidVerification"
$env:JAVA_HOME = (Get-ChildItem "$base/temurin-*/jdk-*" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$base/managed-android-sdk"
$env:GRADLE_USER_HOME = "$base/gradle"
$gradle = (Get-ChildItem "$base/gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-*/bin/gradle.bat" | Select-Object -First 1).FullName
& $gradle assembleRelease
```

의존성이 이미 캐시된 경우에는 `--offline`으로 빌드할 수 있다. 결과는 `build/outputs/apk/release/*unsigned.apk`이다.

**기존 설치와 서명 호환성** — 기존 정식 APK는 이 PC 사용자 프로필의 Android 개발용 키로 서명됐다. 다른 PC에서 새로 만든 동일 이름의 키는 호환되지 않는다. 키 파일이나 GitHub 토큰을 커밋하지 않는다. 공식 업데이트의 인증서 SHA-256은 아래 값과 같아야 한다.

```text
9b76be478ce899ab17caba5282606b08d7f6feba074a94e9790017db2b77a69d
```

```powershell
$apk = ./package-release.ps1
$adb = "$env:ANDROID_HOME/platform-tools/adb.exe"
& $adb devices -l
# 기존 Krono의 일련번호. 연결 상태와 모델 확인 후 이 기기만 지정한다.
$krono = "8ef4056a"
& $adb -s $krono shell getprop ro.product.model
& $adb -s $krono install --no-incremental -r $apk
& $adb -s $krono shell am start -W -n kr.krono.shelf/.ShelfActivity
```

새 정식 APK는 항상 package-release.ps1로 만든다. 이 스크립트는 패키지·서명을 확인한 후 로컬에 최신 및 직전 versionCode의 정식 APK를 보관하고 더 오래된 배포본과 짝이 되는 .idsig를 정리한다. GitHub 릴리스 이력은 유지한다.

빌드·서명·검증·설치 단계가 각각 성공한 뒤 다음 단계로 진행한다. 서명 충돌 시 삭제 후 재설치는 기존 앱 데이터를 지우므로 중단하고 기존 서명을 확인한다. 이미 배포한 v28 APK의 SHA-256은 `2c8d3b9e4bcef1053e43507136cb6ca2237057d457ff26cf1b048516a4bb96ec`이다.

## 검증 및 남은 사항

- 에뮬레이터용 `tests/emulator_smoke.py`는 새 앱 데이터, 최소 두 페이지의 설치 앱, 설정 앱을 전제로 한다. 테스트 APK를 에뮬레이터에 설치하고 홈을 연 뒤 `python tests/emulator_smoke.py <adb.exe> <emulator-일련번호>`로 실행한다. 테스트는 즐겨찾기를 변경하므로 개인 Krono를 대상으로 쓰지 않는다.
- 직전 작업에서 Krono로 확인한 항목은 달력의 읽은 날, 책 제목 줄바꿈, 표지와 메타데이터 배치, 3초 편집 진입, 제목 검색을 통한 저자 표시, 시계 메뉴의 새 앱 이름이다. 편집 회귀를 확인할 때는 저장·취소와 다음 책에서 이전 책의 수정값이 나타나지 않는지도 점검한다.
- 밀리 일반판이 위젯 딥링크로 시작한 뒤 본문 전에 종료된 사례가 있었다. 마지막 페이지 진입 성공을 가정하지 않는다. 실제 스마트 다이얼 입력은 하드웨어로 확인한다.
- 공개 릴리스 배포 후 로그인 없이 최신 릴리스 조회 및 APK 다운로드가 가능한지, 받은 파일의 SHA-256이 릴리스 자산과 일치하는지 확인한다.

밀리의서재 E ink의 도서 카드는 제목과 저자로 교보문고 표지를 검색해 기기에 캐시한다. 수동 표지가 우선이며, 도서 카드를 2초간 누르면 편집창이 열린다.


<!-- shared-agent-handoff:v1 -->
## Cursor · Codex 인수인계

- 같은 PC에서 이어갈 때는 다음 에이전트가 같은 Git 루트 또는 정확히 같은 worktree를 엽니다. 별도 worktree를 기본으로 만들거나 같은 파일을 두 에이전트가 동시에 수정하지 않습니다.
- 시작: PROJECT.md와 WORKLOG.md의 최신 항목을 읽은 뒤 실제 Git 루트, 브랜치, 전체 HEAD, 미커밋·미추적 변경을 확인합니다. 기록이 실제 상태와 다르면 덮어쓰거나 추측하지 않고 차이를 먼저 확인합니다.
- 종료·중단: WORKLOG.md 끝에 날짜(KST), 사용 에이전트, 브랜치·HEAD, 승인 범위, 변경 파일, 검증 결과(미실행 포함), 다음 할 일 한 가지를 추가합니다. 기존 기록과 사용자 변경은 보존합니다.
- 파일은 같은 폴더에서 바로 보이지만 채팅 기록은 넘어가지 않습니다. 다른 PC·클라우드에서는 승인된 저장소와 커밋을 사용합니다. 이 지침은 새 변경·푸시·병합·빌드·배포를 승인하지 않습니다. 로컬 커밋은 아래의 작업 종료 지침을 따릅니다. 민감정보는 기록하지 않습니다.
<!-- /shared-agent-handoff:v1 -->

<!-- local-commit-only:v1 -->
## 작업 종료 시 로컬 커밋

- 사용자가 이미 승인한 변경을 완료하고 해당 검증까지 마쳤으면, WORKLOG.md 끝에 날짜(KST), 에이전트, 시작 브랜치·HEAD, 승인 범위, 변경 파일, 검증 결과와 다음 할 일을 기록한다. 변경 파일과 이번 기록만 같은 로컬 Git 커밋에 남긴다. 읽기만 했거나 변경이 없거나 검증이 끝나지 않았으면 자동 커밋하지 않는다.
- 스테이징 전 실제 Git 루트·브랜치·HEAD와 변경 범위를 확인한다. 기존 스테이징이 있거나 다른 작업의 변경이 같은 파일(작업 기록 포함)에 섞여 승인 범위를 분리할 수 없으면 기록은 보존하고 자동 커밋하지 않는다. 파일을 명시해 스테이징하고 커밋 직전 목록과 diff를 검사한다. 비밀값·개인정보·빌드 산출물은 포함하지 않는다.
- 이 규칙은 새 파일 변경을 승인하지 않는다. 일반 작업 종료 시에는 로컬 커밋까지만 한다. 기존 원격 동기화 절차가 있더라도 푸시·병합·빌드·배포는 해당 작업을 별도로 요청하거나 승인한 경우에만 한다. 앱별 검증·보안 절차를 지키고, 권한·Git 작성자·서명·훅 문제로 막히면 우회하지 않고 알린다.
<!-- /local-commit-only:v1 -->


<!-- deployment-approval-guide-v1 -->
## 배포 전에 확인할 것

- 빌드·원격 푸시·머지·설치·배포를 요청받으면 먼저 저장소 루트의 `DEPLOY.md`를 읽는다. 일반 작업은 기존 지침대로 로컬 커밋까지만 한다.
- 앱, 브랜치와 정확한 커밋 SHA, 테스트/운영 대상, 실행 명령과 영향, 사전 검증과 되돌릴 기준을 보여준 뒤 해당 범위를 명시적으로 승인받는다. 푸시·머지가 자동 배포를 유발하면 그 동작 전에 승인받는다.
- 기준 소스나 권한이 불명확하면 추측하거나 우회하지 않는다. 권한 확인·승인은 실제 게시와 구분하며, 앱별로 더 엄격한 제한을 덮어쓰지 않는다.
