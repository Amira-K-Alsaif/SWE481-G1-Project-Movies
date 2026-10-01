export interface ImportStarted {
  importId: string;
  status: 'processing';
}

export interface ImportResult {
  importId: string;
  status: 'processing' | 'done' | 'failed';
  moviesAdded: number;
  starsAdded: number;
  genresAdded: number;
  skipped: number;
  error?: string;
}
