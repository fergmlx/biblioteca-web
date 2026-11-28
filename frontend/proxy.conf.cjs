module.exports = {
  "/biblioteca-backend/portal/**": {
    target: process.env.BIBLIOTECA_API_ORIGIN || "https://biblioteca-web-api.onrender.com",
    changeOrigin: true,
    secure: true
  }
};
