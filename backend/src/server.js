import express from 'express';
import cors from 'cors';
import musicRoutes from './routes/musicRoutes.js';

const app = express();
const PORT = process.env.PORT || 3000;

app.use(cors());
app.use(express.json({ limit: '1mb' }));

app.get('/health', (_req, res) => {
  res.json({
    service: 'LIVORA Music Provider API',
    status: 'ok',
    provider: process.env.INNERTUBE_ENABLED !== 'false' ? 'experimental_innertube' : 'disabled'
  });
});

app.use('/api/music', musicRoutes);

app.use((err, _req, res, _next) => {
  const status = err.status || 500;
  res.status(status).json({
    error: err.message || 'Internal Server Error'
  });
});

app.listen(PORT, () => {
  console.log(`LIVORA Provider API listening on port ${PORT}`);
});
