/** Response of POST /api/v1/dashboard/imports (202 Accepted) */
export interface ImportStarted {
  importId: string;
  status: 'processing';
}

/** Response of GET /api/v1/dashboard/imports/:importId ("error" only when failed) */
export interface ImportResult {
  importId: string;
  status: 'processing' | 'done' | 'failed';
  moviesAdded: number;
  starsAdded: number;
  genresAdded: number;
  skipped: number;
  error?: string;
}
