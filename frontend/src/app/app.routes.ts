import { Routes } from '@angular/router';
import { Browse } from './pages/browse/browse';
import { MovieList } from './pages/movie-list/movie-list';
import { DashboardImport } from './pages/dashboard-import/dashboard-import';

export const routes: Routes = [
  { path: 'browse', component: Browse },
  { path: 'movies', component: MovieList },
  { path: 'dashboard/import', component: DashboardImport },
];
