import "dotenv/config";
import express from "express";

const app = express();
app.use(express.json({ limit: "256kb" }));

app.get("/health", (_req, res) => {
  res.json({ status: "ok", service: "JUSU DRIVE API" });
});

app.get("/", (_req, res) => {
  res.json({
    name: "JUSU DRIVE API",
    status: "scaffold",
    message: "Authentication and Pinata upload routes are not enabled yet."
  });
});

const port = Number(process.env.PORT ?? 8080);
app.listen(port, () => {
  console.log(`JUSU DRIVE API listening on port ${port}`);
});
