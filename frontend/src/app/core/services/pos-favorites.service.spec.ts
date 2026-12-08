import { TestBed } from '@angular/core/testing';
import { MAX_POS_FAVORITES, PosFavoritesService } from './pos-favorites.service';

describe('PosFavoritesService (TASK-1005)', () => {
  let service: PosFavoritesService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({});
    service = TestBed.inject(PosFavoritesService);
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('persiste favoritos por tenant, sucursal y usuario en localStorage de forma aislada', () => {
    service.setContext('tenant-1', 'branch-1', 'user-a');
    expect(service.favoriteIds()).toEqual([]);

    service.toggleFavorite('prod-1');
    service.toggleFavorite('prod-2');
    expect(service.favoriteIds()).toEqual(['prod-1', 'prod-2']);
    expect(service.isFavorite('prod-1')).toBe(true);
    expect(service.isFavorite('prod-99')).toBe(false);

    const rawSaved = localStorage.getItem('tecton_pos_favorites:tenant-1:branch-1:user-a');
    expect(rawSaved).toBeTruthy();
    expect(JSON.parse(rawSaved!)).toEqual(['prod-1', 'prod-2']);

    // Cambiar de cajero aisla sus propios favoritos
    service.setContext('tenant-1', 'branch-1', 'user-b');
    expect(service.favoriteIds()).toEqual([]);
    service.toggleFavorite('prod-3');
    expect(service.favoriteIds()).toEqual(['prod-3']);

    // Regresar al cajero A recupera sus favoritos intactos
    service.setContext('tenant-1', 'branch-1', 'user-a');
    expect(service.favoriteIds()).toEqual(['prod-1', 'prod-2']);
  });

  it('quita favorito al alternar por segunda vez, respeta máximo y limpia lista', () => {
    service.setContext('t1', 'b1', 'u1');

    for (let i = 1; i <= MAX_POS_FAVORITES + 3; i += 1) {
      service.toggleFavorite(`p-${i}`);
    }
    expect(service.favoriteIds().length).toBe(MAX_POS_FAVORITES);
    expect(service.favoriteIds()).not.toContain(`p-${MAX_POS_FAVORITES + 1}`);

    service.toggleFavorite('p-1');
    expect(service.isFavorite('p-1')).toBe(false);
    expect(service.favoriteIds().length).toBe(MAX_POS_FAVORITES - 1);

    service.clearFavorites();
    expect(service.favoriteIds()).toEqual([]);
    expect(localStorage.getItem('tecton_pos_favorites:t1:b1:u1')).toBe('[]');
  });

  it('tolera JSON corrupto en localStorage sin lanzar excepción', () => {
    localStorage.setItem('tecton_pos_favorites:t1:b1:u2', '{corrupt-json');
    service.setContext('t1', 'b1', 'u2');
    expect(service.favoriteIds()).toEqual([]);
  });
});
