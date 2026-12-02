import { Router } from 'express';
import { ExperimentalInnerTubeProvider } from '../providers/innerTubeProvider.js';
import { LicensedCatalogProvider } from '../providers/licensedCatalogProvider.js';
import { innerTubeBodySchema, validateBody } from '../middleware/validate.js';

const router = Router();
const providerEnabled = process.env.INNERTUBE_ENABLED !== 'false';
const provider = new ExperimentalInnerTubeProvider(providerEnabled);
const catalogProvider = new LicensedCatalogProvider();

router.get('/health', (_req, res) => {
  res.json({
    service: 'livora-music-gateway',
    status: 'ok',
    innerTubeEnabled: providerEnabled
  });
});

router.get('/catalog/trending', async (req, res, next) => {
  try {
    const data = await catalogProvider.getTrending(req.query.genre, req.query.limit);
    res.json(data);
  } catch (err) {
    next(err);
  }
});

router.get('/catalog/search', async (req, res, next) => {
  try {
    const data = await catalogProvider.searchTracks(req.query.q, req.query.limit);
    res.json(data);
  } catch (err) {
    next(err);
  }
});

const ENDPOINT_MAP = [
  { route: '/search', target: 'search' },
  { route: '/browse', target: 'browse' },
  { route: '/next', target: 'next' },
  { route: '/music/get_search_suggestions', target: 'music/get_search_suggestions' },
  { route: '/music/get_queue', target: 'music/get_queue' },
  { route: '/player', target: 'player' },
  { route: '/get_transcript', target: 'get_transcript' }
];

for (const { route, target } of ENDPOINT_MAP) {
  router.post(route, validateBody(innerTubeBodySchema), async (req, res, next) => {
    try {
      const data = await provider.forward(target, req.validatedBody, {
        ctoken: req.query.ctoken,
        continuation: req.query.continuation
      });
      res.json(data);
    } catch (err) {
      next(err);
    }
  });
}

export default router;
