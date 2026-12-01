# SonarPlayer

**SonarPlayer** — музыкальный плеер для **Android** и **iOS**, построенный на **Kotlin Multiplatform** + **Compose Multiplatform (Material 3)**. Общая бизнес-логика и UI лежат в модуле `shared`, платформенные оболочки — в `androidApp` (Android) и `iosApp` (iOS/SwiftUI + Compose).

Приложение воспроизводит **аудиофайлы, найденные на самом устройстве**, показывает библиотеку по папкам, автоматические плейлисты, полноэкранный плеер и экран **Lyrics**. На Android дополнительно подтягиваются тексты и сведения о песне/артисте из интернета и кэшируются локально.

## Скриншот

![Скриншот SonarPlayer](screens/Screenshot1.png)

---

## Что умеет приложение

### Сканирование музыки на устройстве

- Находит аудиофайлы в локальном хранилище и объединяет результаты без дублей, сортируя по названию.
- Поддерживает широкий набор аудиорасширений. **Android** (`DeviceMusicScanner.android.kt`): `mp3, m4a, aac, wav, flac, ogg, oga, opus, 3gp, 3gpp, amr, mid, midi, xmf, mxmf, rtttl, rtx, ota, imy, mpga, aif, aifc, aiff, wma, m4b, m4p, mka, ape, wv, tta, dts, ac3, spx, webm, weba`. **iOS** (`DeviceMusicScanner.ios.kt`): `mp3, m4a, wav, aac, flac, aiff, aif, caf, ogg, opus`.
- **Android**: читает `MediaStore` (название, артист, альбом, длительность, папка), дополнительно сканирует файловую систему; корни включают `Music`, `Download`, `Podcasts`, `Audiobooks`, `Ringtones`, `Notifications`, `Alarms`, `DCIM`, `Movies`, `Android/media`, корень внешнего хранилища, вторичные тома под `/storage` (SD-карта / USB-OTG) и app-specific external-папки; перед сканированием просит системный `MediaScanner` переиндексировать публичные аудиопапки. Если названия нет — берётся имя файла; артист по умолчанию `Unknown artist`; папка — bucket/relative-path/имя директории.
- **iOS**: сканирует `Documents`, `Music`, `Downloads` и папки, добавленные пользователем; теги не читаются (артист `Unknown artist`, длительность не определяется). В интерфейсе есть кнопка `folder.badge.plus` открывающая `UIDocumentPickerViewController` для выбора папки; путь передаётся в `addIosMusicFolder(...)`, сохраняется в `IosMusicFolders`, библиотека обновляется. На iOS нет проверки/запроса прав в коде приложения.
- **Android-права**: `INTERNET`, `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (до SDK 32), `MANAGE_EXTERNAL_STORAGE` (SDK 30+). При старте запрашиваются права на аудио; на Android 11+ приложение открывает системный экран «Доступ ко всем файлам». Библиотека обновляется при запуске и в `onResume`, кнопкой «Refresh», а на iOS — через `refreshIosMusicLibrary()` / `addIosMusicFolder(...)`.
- Плейлисты **не создаются вручную и не хранятся**: автоматически строятся `Playlist` — один `All tracks` (`id="all"`) по всей библиотеке плюс один плейлист на каждую папку (`id="folder:<имя>"`), с подписью `N tracks`.

### Экраны

Навигация простая, без Decompose/Compose Navigation: стек `Screen` в `App.kt`, нижняя `NavigationBar` с **Home** и **Library**, `MiniPlayer`, отдельные экраны `Playlist`, `Player`, `Lyrics`.

- **Home** (`presentation/feature/home`): заголовок `SonarPlayer`, кнопка обновления; чипсы `All`, `Chill`, `Workout`, `Focus`, `Late Night`. Чипсы не отдельные категории, а фильтр по ключевому слову в названии/артисте/папке/альбоме (`All` — без фильтра; для `Late Night` ключевое слово `night`, остальные — lowercase-имя чипса); секции `For You` (авто-плейлисты) и `Trending Now` (треки библиотеки после фильтра, сами по себе не «тренды»); пустое состояние `No music found`; ошибка сканирования.
- **Library** (`presentation/feature/library`): заголовок `Your Library`, обновление, поиск `Search tracks & folders` по названию/артисту/папке, ряд `Folders` с числом треков, `All tracks`, воспроизведение трека, `PlayFolder` — очередь из всех треков папки; кнопка Lyrics у каждого трека.
- **Playlist** (`presentation/feature/playlist`): обложка-заглушка, название, `N tracks` + общая длительность, `Shuffle`, `Play`, список треков, Lyrics. Кнопка `Play` (`PlaylistEvent.PlayAll(shuffle=false)`) ставит очередь с начала; `Shuffle` (`PlayAll(shuffle=true)`) вызывает `toggleShuffle()` и ставит очередь с начала (переключает флаг, не гарантирует включение).
- **Player / Now Playing** (`presentation/feature/player`): обложка-заглушка, название, артист, `N/M` позиция в очереди, перемотка slider-ом (`SeekToFraction`), текущее время/длительность, `Shuffle`, `Previous`, `Play/Pause`, `Next`, `Repeat`; ошибки воспроизведения. Кнопка back возвращает назад; отдельного экрана очереди нет (`PlayerEffect.OpenQueue` не открывает UI).
- **MiniPlayer**: над навигацией, если есть текущий трек и открыт не Player; название/артист, `Play/Pause`, тап открывает Player.
- **Lyrics** (`presentation/feature/lyrics`): заголовок `Lyrics`, back, `Retry`, кнопка-иконка `Refresh` (force refresh, bypass cache); по центру название/артист; блок сведений об авторе (страна, до 3 жанров, биография); plain-текст песни сохраняет разбивку на куплеты пустой строкой; `No lyrics available`; загрузка; ошибка. Синхронизированный LRC (`lyricsSynced`) кэшируется, но **не отображается** как karaoke/синхронизированный текст; обычный текст берётся из `lyricsPlain`.

### Воспроизведение

Единый app-wide `MusicPlayerController` (`player/MusicPlayerController.kt`) хранит `PlaybackState` (`StateFlow`), очередь, индекс, `shuffle`, `repeatMode`, позицию/длительность, `isPrepared`, `error`; обновляет позицию каждые 500 мс.

- `playTrack`, `setQueue`, `togglePlayPause`, `resume`, `pause`, `next`, `previous`, `seekTo`, `seekToFraction`, `stop`, `release`.
- **RepeatMode**: `OFF -> ALL -> ONE -> OFF`. На **автоматическом завершении** трека: `ONE` перезапускает текущий; `ALL` переходит к следующему с wrap; `OFF` переходит к следующему, а в конце очереди останавливается. Ручной `next()` не проверяет `ONE`; в `OFF` на последнем треке перезагружает текущий, в `ALL` wrap. Shuffle на автоматическом завершении **не** применяется.
- **Shuffle**: случайный следующий индекс для ручного `next()` (не равный текущему); не перемешивает саму очередь и не влияет на автоматический переход при завершении трека.
- `previous` перематывает в начало, если позиция > 3 сек, иначе переходит к предыдущему; `seekTo` клампится к `0..duration`.
- **Движок**: Android — `android.media.MediaPlayer`; iOS — `AVFAudio.AVAudioPlayer`. `PlatformAudioPlayer` `expect/actual`. Android `content://`, `file://`, `http(s)`, `android.resource`; iOS `file://`, path, URL.
- Очередь, позиция, shuffle/repeat **не персистятся**; нет sleep timer, скорости, эквалайзера, избранного; обложки не загружаются (заглушка `MusicNote`).
- **Android background**: `androidApp` добавляет AndroidX Media3 `PlaybackService : MediaSessionService`, `mediaPlayback` foreground service, `MediaSession`, `MediaButtonReceiver`, `MediaStyle`-уведомление через `DefaultMediaNotificationProvider`, permissions `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`. Управление: play/pause, previous, next, seek, repeat/shuffle; тап открывает `MainActivity`. Android 13+ требует runtime-запрос `POST_NOTIFICATIONS`. Сам сервис не реализует второй `MediaPlayer`; он адаптирует shared `MusicPlayerController`. Очередь и состояние по-прежнему не персистятся.

### Тексты и метаданные (Lyrics) + кэш

- **Android**: `RoomLyricsRepository` + Room SQLite `musicmeta_cache.db`, таблицы `songs` + `artists`, `@Upsert`, reactive `Flow`, keyed by `queryKey = track.id`; Room `version = 2`, `fallbackToDestructiveMigration()` (без миграций, при апгрейде БД пересоздаётся), схемы в `androidApp/schemas`. Cache-first: DB -> UI; на промах `ensureSongAndArtist` -> интернет -> запись в Room -> повторная эмиссия. `forceRefresh` перезапрашивает источник, игнорируя cache. `LyricsNotAvailableException`, если ничего не найдено и нечего кэшировать.
- **Источник Android-only**: `musicmeta-core` (`io.github.famesjranko:musicmeta-core`, `EnrichmentEngine.Builder().contact(...).withDefaultProviders().build()`) — keyless-провайдеры включая **MusicBrainz**, **LRCLIB** (lyrics), **Wikipedia** и др.; `contact` для User-Agent = `androidContext().packageName`. Обёртка `MusicMetaEnricher` (`MusicMetaEnrichment.android.kt`, `com.kmp.sonarplayer.data.musicmeta`, shared `androidMain`). Приложение само не использует Ktor; сетевой доступ `INTERNET` для musicmeta. (Отдельный `MusicMetaCachedRepository` с TTL 7 дней существует, но в Koin для `LyricsRepository` подключён `RoomLyricsRepository`.)
- **Запрос идентификации**: сначала реальные аудиотеги локального файла (`MediaMetadataRetriever`; title/artist/albumArtist/album/composer/genre/duration/year; `Unknown artist` не отправляется), затем fallback по имени файла (`title`, display name; расширение убирается, `_`->` `, ведущий номер трека удаляется, best-effort split `Artist - Title`, `-`/`–`/`—`); full song требует title + artist; если тегов нет, а артист/альбом есть, название может быть взято из имени файла; ничего не выдумывается.
- Кэшируются песня (`SongEntity`: `queryKey`, `cacheSource`, title, `artist`, `artistName`, album, duration, genres, `lyricsPlain`, `lyricsSynced`, `lyricsInstrumental`, `musicBrainzId`, `isrc`, `wikidataId`, `fetchedAtMs`; `SongInfo` (domain): `id`, title, `artistName`, album, duration, genres, `lyricsPlain`, `lyricsSynced`, `lyricsInstrumental`, `musicBrainzId`, `isrc`, `wikidataId`, `fetchedAtMs`; `canonicalStatus` хранится в `SongEntity`, но не выводится в `SongInfo`/UI) и автор (`ArtistEntity`/`ArtistInfo`: name normalized lowercase + collapsed whitespace, bio + source, genres, country ISO-3166-1 alpha-2, photoUrl, `musicBrainzId`, `wikidataId`, members `name (role)`, canonicalStatus, `fetchedAtMs`). UI показывает подмножество.
- **iOS**: `LyricsRepositoryImpl` no-database fallback — `observeSongAndArtist` всегда `null`, `ensureSongAndArtist` возвращает `Result.failure(LyricsNotAvailableException)`. Экран Lyrics открывается, но источника текстов/метаданных нет.

### Архитектура

**Clean Architecture + MVVM/MVI**, shared `commonMain`, платформенные `androidMain` / `iosMain`, `expect/actual`, **Koin DI**, **Kotlin Coroutines + Flow**, Compose Multiplatform Material3.

- `domain`: `model`, `repository`, `usecase`. Модели `Track`, `AudioFolder`, `Playlist`, `PlaybackState`, `RepeatMode`, `SongInfo`, `ArtistInfo`, `SongWithArtist`, `LyricsItem`. `MusicRepository`, `LyricsRepository`; `GetTracksUseCase`, `GetAudioFoldersUseCase`, `GetPlaylistsUseCase`, `RefreshLibraryUseCase`, `GetLyricsUseCase`.
- `data`: `DeviceMusicScanner`, `MusicRepositoryImpl`, `LyricsRepositoryImpl`; Android `musicmeta` (`MusicMetaEnricher` в shared `androidMain`, Room-кэш в `androidApp`); iOS `IosMusicFolders`.
- `presentation`: `feature/home|library|playlist|player|lyrics`, `core` (`SonarPlayerTheme`, `formatDuration`, `SampleData`, `ObserveAsEvents`), `ViewModel` + `StateFlow` + `Channel`, `*Route`/`*Screen`.
- `util`: `AppLog` (Android -> `android.util.Log`, iOS -> `println`).
- DI: `appModule` + `musicModule`, `homeModule`, `libraryModule`, `playlistModule`, `playerModule`, `lyricsModule`; Android добавляет `androidMusicMetaModule`; iOS добавляет `iosLyricsModule`.
- **Android** (`androidApp` `com.kmp.sonarplayer`): `MainActivity`, `PlaybackService` (`com.kmp.sonarplayer.player`, Media3 `MediaSessionService`), KSP, permissions. `androidApp` `com.kmp.sonarplayer.musicmeta`: `androidMusicMetaModule`, `RoomLyricsRepository`, `MusicMetaDatabase`, `SongEntity`, `ArtistEntity`, `SongDao`/`ArtistDao` (`MusicMetaDao.kt`), `MusicMetaCachedRepository`, Room. Shared `androidMain`: `DeviceMusicScanner`, `PlatformAudioPlayer` (`android.media.MediaPlayer`), `AndroidAudioContext`, `MusicMetaEnricher`, `MediaStore`.
- **iOS**: `MainViewController`, `ComposeUIViewController`, SwiftUI `ContentView`, `FolderPicker`, `addIosMusicFolder`, `refreshIosMusicLibrary`, `AVAudioPlayer`, framework `Shared`, targets `iosArm64` + `iosSimulatorArm64`.
- **Технологии**: Kotlin `2.4.21`, KMP, Compose Multiplatform `1.12.2`, Material3 `1.12.0-alpha03`, Koin `4.0.0`, kotlinx-coroutines `1.10.2`, AGP `9.1.1`, KSP `2.3.14`, Room `2.8.5`, AndroidX Media3 `1.11.1`, musicmeta `0.14.0`, Android `minSdk 26`, `compileSdk/targetSdk 37`, Gradle Version Catalog `gradle/libs.versions.toml`, `minifyEnabled=false`.
- Тема: `SonarPlayerTheme`, Material3 dark/light, палитра purple/blue; `formatDuration` `m:ss`/`h:mm:ss`.

---

## Структура проекта

Это Kotlin Multiplatform проект для Android + iOS.

* [`/androidApp`](./androidApp) — Android-приложение: `MainActivity`, `com.kmp.sonarplayer.player.PlaybackService`, ресурсы, `com.kmp.sonarplayer.musicmeta` (Room-кэш + `androidMusicMetaModule`), Room; applicationId `com.kmp.sonarplayer`, `SonarPlayer`.
* [`/iosApp`](./iosApp) — iOS-приложение: SwiftUI-оболочка + `ComposeUIViewController`, `PRODUCT_NAME=SonarPlayer`, `PRODUCT_BUNDLE_IDENTIFIER=com.kmp.sonarplayer.SonarPlayer$(TEAM_ID)`.
* [`/shared`](./shared/src) — общий Compose Multiplatform код и бизнес-логика.
  - [`commonMain`](./shared/src/commonMain/kotlin) — общий Kotlin/Compose код; ресурсы `composeResources`.
  - [`androidMain`](./shared/src/androidMain/kotlin) — Android-specific (в т.ч. `MusicMetaEnricher`, `PlatformAudioPlayer`, `AndroidAudioContext`); [`iosMain`](./shared/src/iosMain/kotlin) — iOS-specific.
  - `androidHostTest`, `androidDeviceTest`, `commonTest`, `iosTest`.
* [`screens`](./screens) — скриншоты.
* `.opencode/AGENTS.md` — project rules/agent notes.

## Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- iOS app: open the [`/iosApp`](./iosApp) directory in Xcode and run it from there.

## Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

В текущем коде нет пользовательских тестов в `commonTest` / `androidHostTest` / `androidDeviceTest` / `iosTest`; Gradle `kotlin-test` подключён.

---

## Текущие ограничения (соответствуют коду)

- Аудио только с устройства; нет стриминговых источников/облака/радио, podcasts-подписок отдельно от папок, редактирования тегов, записи. (`MediaPlayer` технически умеет `http(s)`, но приложение создаёт треки только из локальных файлов.)
- Нет user-created playlists/favorites, нет постоянного хранения очереди, нет sleep timer/speed/equalizer, нет cover art. Android-фоновое воспроизведение использует Media3 `MediaSessionService`, но очередь/позиция не персистятся; iOS background audio отдельно не настроен.
- Lyrics UI показывает plain text + artist info; synced LRC кэшируется, но не отображается.
- Android metadata/lyrics internet + Room cache — только Android; iOS Lyrics без источника.
- UI-строки приложения на английском
---
