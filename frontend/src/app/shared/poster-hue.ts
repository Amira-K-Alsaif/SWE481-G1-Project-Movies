/** The number of violet-to-magenta variants defined in styles.css (poster-hue-0 ... poster-hue-7). */
export const POSTER_HUE_COUNT = 8;

/**
 * Picks the colour variant of a movie card from the movie title.
 * The same title always gets the same variant.
 */
export function posterHueClass(title: string): string {
  let hash = 0;
  for (const char of title) {
    hash = (hash * 31 + char.charCodeAt(0)) % 1000;
  }
  return `poster-hue-${hash % POSTER_HUE_COUNT}`;
}
