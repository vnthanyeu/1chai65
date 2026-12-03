### 📲 Tải ứng dụng cho Android
👉 **[Bấm vào đây để tải 1chai65 (Bản mới nhất)](https://github.com/vnthanyeu/1chai65/releases/download/latest/1chai65-latest.apk)**

 

*(Lưu ý: Khi cài đặt trên điện thoại Android, nếu máy hỏi xác nhận nguồn không xác định, hãy chọn **"Vẫn cài đặt"**).*

# 1chai65 - Chill Music Player (Android)

Native Android application rewritten in Kotlin and Jetpack Compose from the original `1chai65` web music player and realtime chat room.

## Core Features
- **Online SoundCloud Streaming**: Plays the `1chai65/sets/tet-nhac` SoundCloud playlist via an embedded SoundCloud Widget JS bridge (`SoundCloudBridge`).
- **Offline Local Audio Player**: Uses Android Storage Access Framework (`OpenMultipleDocuments`) with persistent URI permissions and `DataStore` persistence to play and remember local audio files.
- **Circular Neon Visualizer & Vinyl Disc**: Custom Compose `Canvas` dual closed-bezier wave rings with 4 synchronized themes (Neon Pink, Cyan, Rainbow, White) and a spinning vinyl disc.
- **Playback Modes**: Shuffle, Repeat Off / All / One, seekable progress bar, marquee song titles, and animated playlist equalizer bars.
- **Meebo-style Realtime Chat Online**: Multi-room chat (`Quán Trà Chanh`, `Chill & Nghe Nhạc`, `Blog Yahoo! 360°`) synced with Firebase Realtime Database REST endpoints, supporting private messages (PM), Buzz shake + synthesized audio tones, rich text formatting (bold, italic, underline, colors), emoji picker, image URL sharing, profile customization, and moderator/admin actions.
- **Social & Adaptive UI**: Share sheet, external Facebook/TikTok/Zalo links, scrolling marquee ticker, and adaptive layouts for phones and tablets.
