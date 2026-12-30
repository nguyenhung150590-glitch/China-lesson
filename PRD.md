# PRD: Ứng dụng Học Tiếng Trung HSK 3.0 (Native Android)

## 1. Mục tiêu sản phẩm (MVP - Lộ trình theo Bài)
Xây dựng ứng dụng Android thuần giúp người Việt học tiếng Trung Giản thể (chuẩn HSK 3.0) theo lộ trình từng Bài học. Mỗi bài gồm 3 bước khép kín:
1. Học Từ vựng (Flashcard 3D + phát âm)
2. Học Ngữ pháp trọng tâm (Công thức + Lưu ý + So sánh câu Sai/Đúng + Ví dụ có phát âm)
3. Luyện Ghép câu (Sắp xếp từ thành câu hoàn chỉnh)

## 2. Tech Stack & Ràng buộc kỹ thuật
- Ngôn ngữ: Kotlin | UI: Jetpack Compose + Material 3 (hỗ trợ Light/Dark Mode)
- Kiến trúc: MVVM + Unidirectional Data Flow + Manual DI (`AppContainer`)
- Build: Gradle Kotlin DSL, compileSdk 35, minSdk 26, targetSdk 35
- Dữ liệu khóa học: Lưu tại `app/src/main/assets/hsk1_course.json`, parse bằng `kotlinx.serialization` với cấu hình `Json { ignoreUnknownKeys = true }`.
- Lưu tiến độ offline (Jetpack DataStore Preferences): Lưu 3 tập ID dạng `Set<String>`:
  - `learned_vocab_ids` (từ đã thuộc)
  - `understood_grammar_ids` (điểm ngữ pháp đã đánh dấu "Đã hiểu")
  - `completed_exercise_ids` (câu ghép đã làm đúng)
- Phát âm: Android `TextToSpeech` (`Locale.SIMPLIFIED_CHINESE` / `zh-CN`), bắt buộc khai báo `<queries>` cho `android.intent.action.TTS_SERVICE` trong `AndroidManifest.xml`. Hỗ trợ tốc độ chuẩn (1.0f) và chậm (0.65f).

## 3. Cấu trúc JSON (`assets/hsk1_course.json`)
- `CourseData`: `level` (String), `version` (String), `lessons` (List<Lesson>)
- `Lesson`: `id`, `lessonNumber`, `titleHanzi`, `titlePinyin`, `titleVi`, `vocabularies`, `grammars`, `sentenceExercises`
- `VocabWord`: `id`, `hanzi`, `hanViet` (String? = null), `pinyin`, `meaningVi`, `exampleHanzi`, `examplePinyin`, `exampleVi`
- `GrammarPoint`: `id`, `code`, `titleHanzi`, `titleVi`, `formula`, `meaning`, `notes`, `commonMistakes` (List<GrammarMistake>: `wrong`, `right`, `reason`), `examples` (List<GrammarExample>: `hanzi`, `pinyin`, `meaningVi`)
- `SentenceExercise`: `id`, `correctTokens` (List<String>), `correctSentence`, `pinyin`, `meaningVi`

*Ghi chú dữ liệu MVP:* Trong lúc code khung app, tạo sẵn dữ liệu mẫu chuẩn cho 2 bài đầu (`Bài 2: 我叫李文` và `Bài 3: 我是中国人`, mỗi bài ít nhất 5 từ vựng, 2 điểm ngữ pháp, 3 câu ghép) để test toàn bộ luồng. Sau khi app build chạy ổn, tôi sẽ thay file `hsk1_course.json` đầy đủ 14 bài vào `assets/`.

## 4. Các màn hình & Luồng người dùng
1. **HomeScreen (Lộ trình HSK 1):**
   - Thẻ tổng quan tiến độ toàn khóa HSK 1 (số từ đã thuộc, số điểm ngữ pháp đã hiểu, số bài tập ghép câu đã hoàn thành) + nút "Đặt lại tiến độ" (có AlertDialog xác nhận).
   - Danh sách các Bài học (Lesson Card): hiển thị số bài, tiêu đề chữ Hán + Pinyin + tiếng Việt, và thanh tiến độ riêng của từng bài.
2. **LessonDetailScreen (Chi tiết 1 Bài học):**
   - Hiển thị 3 thẻ hoạt động theo đúng thứ tự học:
     - **Bước 1: Từ vựng** (hiển thị X/Y từ đã thuộc) → mở `FlashcardScreen`.
     - **Bước 2: Ngữ pháp** (hiển thị X/Y điểm đã hiểu) → mở `GrammarScreen`.
     - **Bước 3: Ghép câu** (hiển thị X/Y câu đã hoàn thành) → mở `SentenceExerciseScreen`.
3. **FlashcardScreen (Học từ vựng của bài):**
   - Hiệu ứng lật thẻ 3D. Mặt trước: Chữ Hán (64sp), nút loa đọc chuẩn (1.0x) và đọc chậm (0.65x) tách riêng sự kiện click.
   - Mặt sau: Pinyin, âm Hán Việt (nếu có), nghĩa tiếng Việt, câu ví dụ kèm nút loa riêng.
   - 2 nút bên dưới: "Chưa nhớ" (đẩy về cuối hàng đợi) và "Đã thuộc" (lưu vào DataStore).
4. **GrammarScreen (Học ngữ pháp của bài):**
   - Danh sách các thẻ điểm ngữ pháp của bài (có thể mở rộng/thu gọn hoặc vuốt từng thẻ).
   - Mỗi thẻ hiển thị rõ: Mã + Tiêu đề, khung **Công thức** nổi bật, **Nghĩa & Lưu ý**, khung đối chiếu **✗ Câu sai → ✓ Câu đúng** kèm giải thích, danh sách **Ví dụ** có nút loa đọc tiếng Trung.
   - Nút gạt/checkbox **"Đã hiểu"** lưu vào DataStore.
5. **SentenceExerciseScreen (Bài tập ghép câu của bài):**
   - Hiển thị nghĩa tiếng Việt gợi ý.
   - Khu vực đáp án (các chip từ người dùng đã chọn, bấm vào để gỡ xuống).
   - Khu vực ngân hàng từ (các chip từ đã được xáo trộn từ `correctTokens`, bấm vào để đưa lên).
   - Nút "Kiểm tra": nếu đúng → hiện chúc mừng, hiển thị Pinyin + tự động hoặc cho bấm loa đọc cả câu chuẩn, lưu vào DataStore và hiện nút "Câu tiếp theo"; nếu sai → báo lỗi nhẹ và cho thử lại hoặc xem đáp án.
