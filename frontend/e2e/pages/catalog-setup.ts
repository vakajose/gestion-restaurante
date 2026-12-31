import { APIRequestContext, expect } from '@playwright/test';

export interface DishExtra {
  name: string;
  price: number;
}

/**
 * Prepara por API un plato demo con un grupo de complementos opcional y devuelve cómo dejarlo
 * igual que antes. Los datos de demostración no incluyen platos con complementos.
 */
export async function givenDishWithExtra(
  request: APIRequestContext,
  dishCode: string,
  extra: DishExtra
): Promise<() => Promise<void>> {
  const login = await request.post('/api/v1/auth/login', {
    data: { tenantIdentifier: 'demo-restaurant', login: 'admin', password: 'admin123' },
  });
  expect(login.ok()).toBeTruthy();
  const session = await login.json();
  const headers = { Authorization: `Bearer ${session.accessToken ?? session.token}` };

  const dishesResponse = await request.get('/api/v1/catalog/dishes', { headers });
  expect(dishesResponse.ok()).toBeTruthy();
  const body = await dishesResponse.json();
  const dishes: { id: string; code: string }[] = Array.isArray(body) ? body : body.content;
  const dish = dishes.find((d) => d.code === dishCode);
  expect(dish, `Falta el plato ${dishCode} en los datos de demostración`).toBeDefined();

  const groupsUrl = `/api/v1/catalog/dishes/${dish!.id}/modifier-groups`;
  const previousGroups: { id: string }[] = await (await request.get(groupsUrl, { headers })).json();

  const created = await request.post('/api/v1/catalog/modifier-groups', {
    headers,
    data: {
      name: `Extras E2E ${Date.now()}`,
      minSelectable: 0,
      maxSelectable: 1,
      isRequired: false,
      modifiers: [{ name: extra.name, additionalPrice: extra.price }],
    },
  });
  expect(created.ok()).toBeTruthy();
  const groupId = (await created.json()).id;
  expect((await request.put(groupsUrl, { headers, data: [groupId] })).ok()).toBeTruthy();

  return async () => {
    const restored = await request.put(groupsUrl, {
      headers,
      data: previousGroups.map((g) => g.id),
    });
    expect(restored.ok()).toBeTruthy();
    const removed = await request.delete(`/api/v1/catalog/modifier-groups/${groupId}`, { headers });
    expect(removed.ok()).toBeTruthy();
  };
}
