import { pathToFileURL } from "node:url";
import express from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import multer from "multer";

const app = express();
const port = Number(process.env.PORT || 8080);
const apiKey = process.env.OPENAI_API_KEY;
const appToken = process.env.APP_ACCESS_TOKEN;
const imageModel = process.env.OPENAI_IMAGE_MODEL || "gpt-image-2.6-flare";
const editModel = process.env.OPENAI_EDIT_MODEL || "gpt-image-2.6-sunburst";

app.disable("x-powered-by");
app.use(helmet());
app.use(cors({ origin: process.env.ALLOWED_ORIGIN || false }));
app.use(express.json({ limit: "1mb" }));
app.set("trust proxy", 1);
app.use(rateLimit({ windowMs: 60_000, limit: 8, standardHeaders: "draft-7", legacyHeaders: false }));

const upload = multer({
  storage: multer.memoryStorage(),
  limits: { files: 16, fileSize: 8 * 1024 * 1024, fields: 8, fieldSize: 32 * 1024 }
});

function requireConfig(req, res, next) {
  if (!apiKey || !appToken) return res.status(503).json({ error: "Image service is not configured. Set OPENAI_API_KEY and an APP_ACCESS_TOKEN of at least 32 characters." });
  if (req.get("authorization") !== `Bearer ${appToken}`) return res.status(401).json({ error: "Unauthorized." });
  next();
}

app.get("/health", (_req, res) => res.json({ ok: true, service: "husliin-sambar-image-api" }));

app.post("/v1/images/generate", requireConfig, async (req, res) => {
  try {
    const prompt = String(req.body?.prompt || "").trim();
    if (!prompt || prompt.length > 6000) return res.status(400).json({ error: "Prompt is required (max 6000 characters)." });
    const response = await fetch("https://api.openai.com/v1/images/generations", {
      method: "POST",
      headers: { Authorization: `Bearer ${apiKey}`, "Content-Type": "application/json" },
      body: JSON.stringify({ model: imageModel, prompt, n: 1, size: "1024x1024", output_format: "png" })
    });
    const payload = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: payload?.error?.message || "Image generation failed." });
    const image = payload?.data?.[0]?.b64_json;
    if (!image) return res.status(502).json({ error: "Image service returned no image." });
    res.json({ image_base64: image, mime_type: "image/png", revised_prompt: payload.data[0].revised_prompt || null });
  } catch {
    res.status(500).json({ error: "Image generation request failed." });
  }
});

app.post("/v1/images/edit", requireConfig, upload.array("images", 16), async (req, res) => {
  try {
    const prompt = String(req.body?.prompt || "").trim();
    if (!prompt || prompt.length > 6000) return res.status(400).json({ error: "Prompt is required (max 6000 characters)." });
    if (!req.files?.length) return res.status(400).json({ error: "At least one reference image is required." });
    const totalBytes = req.files.reduce((sum, file) => sum + file.size, 0);
    if (totalBytes > 60 * 1024 * 1024) return res.status(413).json({ error: "Combined reference images must be 60 MB or smaller." });
    const form = new FormData();
    form.append("model", editModel);
    form.append("prompt", prompt);
    form.append("size", "1024x1024");
    form.append("output_format", "png");
    for (const file of req.files) {
      const allowed = ["image/png", "image/jpeg", "image/webp"];
      if (!allowed.includes(file.mimetype)) return res.status(400).json({ error: "Only PNG, JPEG, and WebP images are accepted." });
      form.append("image[]", new Blob([file.buffer], { type: file.mimetype }), file.originalname || "reference.png");
    }
    const response = await fetch("https://api.openai.com/v1/images/edits", {
      method: "POST",
      headers: { Authorization: `Bearer ${apiKey}` },
      body: form
    });
    const payload = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: payload?.error?.message || "Image edit failed." });
    const image = payload?.data?.[0]?.b64_json;
    if (!image) return res.status(502).json({ error: "Image service returned no edited image." });
    res.json({ image_base64: image, mime_type: "image/png", revised_prompt: payload.data[0].revised_prompt || null });
  } catch {
    res.status(500).json({ error: "Image edit request failed." });
  }
});


// Authenticated configuration probe; deliberately does not call OpenAI or send wish data.
app.get("/v1/wishes/status", requireConfig, (_req, res) => {
  res.set("Cache-Control", "no-store");
  res.json({ok:true, service:"husliin-sambar-wish-chat", apiConfigured:true});
});

app.post("/v1/wishes/chat", requireConfig, async (req, res) => {
  const messages = req.body?.messages;
  if (!Array.isArray(messages) || messages.length < 1 || messages.length > 40 ||
      messages.some(m => !m || !["user", "assistant"].includes(m.role) ||
        typeof m.content !== "string" || !m.content.trim() || m.content.length > 12000) ||
      messages[messages.length - 1].role !== "user") {
    return res.status(400).json({ error: "Invalid conversation." });
  }
  try {
    const response = await fetch("https://api.openai.com/v1/chat/completions", {
      method: "POST",
      headers: { Authorization: `Bearer ${apiKey}`, "Content-Type": "application/json" },
      signal: AbortSignal.timeout(60000),
      body: JSON.stringify({
        model: process.env.OPENAI_CHAT_MODEL || "gpt-4.1-mini",
        messages: [{ role: "system", content: "Монгол хэлээр хүслийн самбарын зөвлөхөөр ажилла. Тодруулах асуулт асуу, бодитой зорилго, хугацаа, хэрэгжүүлэх алхам санал болго. Биелэлтийг батлан амлахгүй. Хэрэглэгч хүсвэл бичвэрийг боловсруул. JSON хэлбэрээр reply (string), proposal (null эсвэл title, goal, timeline, plan, nextAction, feeling, actionSteps талбар бүхий object) буцаа. Баталгаажуулах хүртэл өөрчлөлт хадгалагдаагүй гэж үз." }, ...messages.map(m => ({role:m.role,content:m.content}))],
        response_format: { type: "json_object" }
      })
    });
    if (!response.ok) return res.status(502).json({error:"AI service unavailable."});
    const payload = await response.json();
    const result = JSON.parse(payload.choices[0].message.content);
    if (typeof result.reply !== "string" || !result.reply.trim() || result.reply.length > 12000) throw new Error("Invalid reply");
    const proposal = {};
    for (const key of ["title", "goal", "timeline", "plan", "nextAction", "feeling"]) {
      const value = result.proposal?.[key];
      if (typeof value === "string" && value.trim() && value.length <= 12000) proposal[key] = value;
    }
    const steps = result.proposal?.actionSteps;
    if (Array.isArray(steps) && steps.length >= 1 && steps.length <= 50 && steps.every(x => typeof x === "string" && x.trim() && x.length <= 1000 && !/[\r\n]/.test(x))) proposal.actionSteps = steps;
    res.json({reply:result.reply, proposal:Object.keys(proposal).length ? proposal : null});
  } catch {
    res.status(502).json({error:"AI conversation failed."});
  }
});

export { app };
if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  app.listen(port, "0.0.0.0", () => console.log(`Husliin Sambar image API listening on ${port}`));
}
