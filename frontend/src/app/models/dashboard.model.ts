/** One column of a table in the dashboard metadata. */
export interface ColumnMetadata {
  name: string;
  type: string;
}

/** One table in the response of GET /api/v1/dashboard/metadata */
export interface TableMetadata {
  table: string;
  columns: ColumnMetadata[];
}

/** Body of POST /api/v1/dashboard/stars (birthYear is optional) */
export interface AddStarRequest {
  name: string;
  birthYear?: number;
}

/** Response of POST /api/v1/dashboard/stars */
export interface NewStar {
  id: string;
  name: string;
  birthYear: number | null;
}
