/**
 * Pluggable Licensed / Open-Catalog Streaming Provider for LIVORA Backend.
 * Defaults to public Audius REST API v1 and can be pointed to any licensed
 * music catalog endpoint via LICENSED_CATALOG_BASE_URL.
 */
export class LicensedCatalogProvider {
  constructor(baseUrl = process.env.LICENSED_CATALOG_BASE_URL || 'https://api.audius.co/v1') {
    this.baseUrl = baseUrl.replace(/\/$/, '');
    this.appName = process.env.CATALOG_APP_NAME || 'LIVORA';
  }

  async getTrending(genre = '', limit = 20) {
    const params = new URLSearchParams({
      app_name: this.appName,
      limit: String(Math.min(Math.max(Number(limit) || 20, 1), 50))
    });
    if (genre && typeof genre === 'string' && genre.trim()) {
      params.set('genre', genre.trim());
    }
    const res = await fetch(`${this.baseUrl}/tracks/trending?${params.toString()}`, {
      headers: { Accept: 'application/json' }
    });
    if (!res.ok) {
      throw new Error(`Catalog provider error (${res.status})`);
    }
    return res.json();
  }

  async searchTracks(query, limit = 20) {
    const q = typeof query === 'string' ? query.trim() : '';
    if (!q) {
      return { data: [] };
    }
    const params = new URLSearchParams({
      query: q,
      app_name: this.appName,
      limit: String(Math.min(Math.max(Number(limit) || 20, 1), 50))
    });
    const res = await fetch(`${this.baseUrl}/tracks/search?${params.toString()}`, {
      headers: { Accept: 'application/json' }
    });
    if (!res.ok) {
      throw new Error(`Catalog search error (${res.status})`);
    }
    return res.json();
  }
}
