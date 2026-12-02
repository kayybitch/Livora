const BASE_URL = 'https://music.youtube.com/youtubei/v1';

const DEFAULT_HEADERS = {
  'Content-Type': 'application/json',
  'Origin': 'https://music.youtube.com',
  'Referer': 'https://music.youtube.com/',
  'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36'
};

export class ExperimentalInnerTubeProvider {
  constructor(enabled = true) {
    this.enabled = enabled;
  }

  async forward(endpoint, payload, queryParams = {}) {
    if (!this.enabled) {
      const err = new Error('Experimental InnerTube provider is disabled.');
      err.status = 503;
      throw err;
    }

    const url = new URL(`${BASE_URL}/${endpoint}`);
    url.searchParams.set('prettyPrint', 'false');
    for (const [k, v] of Object.entries(queryParams)) {
      if (v !== undefined && v !== null && String(v).length > 0) {
        url.searchParams.set(k, String(v));
      }
    }

    const response = await fetch(url.toString(), {
      method: 'POST',
      headers: DEFAULT_HEADERS,
      body: JSON.stringify(payload)
    });

    if (!response.ok) {
      const err = new Error(`Upstream metadata provider returned ${response.status}`);
      err.status = response.status;
      throw err;
    }

    return response.json();
  }
}
