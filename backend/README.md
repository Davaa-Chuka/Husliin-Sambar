# Хүслийн самбар — AI зурагны сервер

Энэ бол Android аппын гадна ажиллах серверийн эхлэл. OpenAI API түлхүүрийг APK-д **огт** оруулахгүй.

## Үйлдлүүд
- `GET /health` — серверийн төлөв.
- `POST /v1/images/generate` — текстээс шинэ PNG зураг.
- `POST /v1/images/edit` — нэг буюу хэд хэдэн лавлах зураг ашиглан засварласан PNG.

Одоогийн загварын сонголт: үүсгэхэд `gpt-image-2.6-flare`, засварлахад `gpt-image-2.6-sunburst`. Hosting дээр `OPENAI_IMAGE_MODEL`, `OPENAI_EDIT_MODEL`-оор өөрчилж болно.

## Нууцлал ба аюулгүй байдал
1. `OPENAI_API_KEY` болон `APP_ACCESS_TOKEN`-ийг hosting provider-ийн **Secret / Environment Variables** хэсэгт хадгална.
2. Эдгээр утгыг GitHub-д, APK-д, чатад бүү оруул.
3. Энэ MVP-ийн bearer-token шалгалт нь серверийн эхний хамгаалалт. APK-д тогтмол token суулгах нь аюулгүй биш. Апптай бодитоор холбож нийтэд гаргахаас өмнө хэрэглэгчийн нэвтрэлт, богино настай access token, rate limit/usage quota-г нэмэх шаардлагатай.
4. Хүний нүүрний зураг бол хувийн мэдээлэл. Зөвхөн өөрийн болон зураг ашиглуулах зөвшөөрөл өгсөн хүмүүсийн зургийг оруул. Серверт зураг хадгалахгүй; OpenAI руу дамжуулаад хариуг апп руу буцаана. Үйлчилгээ үзүүлэгчийн өгөгдөл боловсруулах нөхцөлийг нягтал.
5. Энэ сервер AI зураг үүсгэх/засварлах суурь л болно. Зөвхөн сонгосон хүний царайг найдвартай таньж солих, бусад хүнийг маскаар хамгаалах тусгай workflow одоогоор баталгаажаагүй.

## Local run
Node.js 20+ шаардлагатай.

```sh
cd backend
npm install
cp .env.example .env
# .env дотор нууц утгуудыг зөвхөн локал орчинд тохируул
npm start
```

## Deploy
Hosting provider дээр Root Directory-г `backend`, Build Command-г `npm install`, Start Command-г `npm start` гэж тохируул. Дараа нь дээрх нууц утгуудыг provider-ийн secret settings-д оруул. Одоогоор серверийг автоматаар deploy хийгээгүй.


## Render дээр байрлуулах
1. GitHub repository-г Render-д холбоно.
2. Blueprint сонгож repository root дахь `render.yaml`-г ашиглана (эсвэл Web Service үүсгээд Root Directory-г `backend` болгоно).
3. Render-ийн Environment хэсэгт `OPENAI_API_KEY` болон хамгийн багадаа 32 тэмдэгттэй санамсаргүй `APP_ACCESS_TOKEN` утгыг Secret байдлаар оруулна.
4. Deploy дууссаны дараа `https://<service-name>.onrender.com/health` хаяг `ok: true` буцааж байгааг шалгана.
5. Android аппын AI зураг хэсэгт HTTPS service URL болон access token-ийг оруулна.

Render-ийн үнэгүй үйлчилгээ сул үед унтдаг тул эхний хүсэлт удаан эхэлж болно. Үүсгэсэн зураг бүр OpenAI API-ийн тусдаа төлбөр үүсгэнэ. Нууц түлхүүрийг GitHub эсвэл APK-д бүү хадгал.

## Апп доторх хүслийн AI зөвлөх

- POST /v1/wishes/chat — Bearer token болон messages массив (user/assistant) шаарддаг. Хариу нь reply болон proposal (эсвэл null).
- OPENAI_CHAT_MODEL тохиргоо: анхдагч gpt-4.1-mini. OpenAI API дансны төлбөр ChatGPT Plus-ээс тусдаа.
- Android аппын хүсэл засварлах хэсгээс AI чат нээгээд байрлуулсан HTTPS серверийн URL, APP_ACCESS_TOKEN утгаа оруулна. OpenAI API түлхүүрийг аппад оруулахгүй.
- Хүслийн бичвэр болон сүүлийн чат сервер, OpenAI API руу дамжина. Нөөц файлд чатны түүх орно; нөөцөө хувийн газар хадгална. Серверийн token нөөц файлд орохгүй.
- Хэрэглэгч зөвшөөрсний дараа AI санал засварын талбарт орно; Хадгалах товчоор баталгаажуулна.
- Автомат шалгалт: cd backend, npm install, node --test server.test.js. Mock ашигладаг тул API төлбөргүй. Бодит deployment болон төхөөрөмжийн шалгалтыг орлохгүй.

- AI тохиргооны «Холболт шалгах» товч нь GET /v1/wishes/status хаягаар token болон серверийн тохиргоог шалгана. OpenAI API руу хүсэлт илгээхгүй, бодит API түлхүүрийн хүчинтэй байдал болон загварын эрхийг батлахгүй. Үүнийг бодит чатны хүсэлтээр шалгана.
