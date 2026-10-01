import { Routes } from '@angular/router';
import { Browse } from './pages/browse/browse';
import { MovieList } from './pages/movie-list/movie-list';
import { DashboardImport } from './pages/dashboard-import/dashboard-import';
import { Login } from './pages/login/login';
import { DashboardLogin } from './pages/dashboard-login/dashboard-login';
import { Search } from './pages/search/search';
import { FulltextSearch } from './pages/fulltext-search/fulltext-search';
import { SingleMovie } from './pages/movie/movie';
import { SingleStar } from './pages/star/star';

export const routes: Routes = [
  { path: 'browse', component: Browse },
  { path: 'movies', component: MovieList },
  { path: 'dashboard/import', component: DashboardImport },
  { path: 'login', component: Login },
  { path: 'dashboard/login', component: DashboardLogin },
  { path: 'search', component: Search },
  { path: 'search/fulltext', component: FulltextSearch },
  { path: 'movies/:id', component: SingleMovie },
  { path: 'stars/:id', component: SingleStar },
];
