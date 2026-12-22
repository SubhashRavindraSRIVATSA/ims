import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ProductList } from './product-list';

describe('ProductList', () => {
  let fixture: ComponentFixture<ProductList>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductList],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(ProductList);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  it('renders products returned by the API', async () => {
    http.expectOne('http://localhost:8080/api/categories').flush([{ id: 1, name: 'Dairy' }]);
    http.expectOne('http://localhost:8080/api/products').flush([
      { id: 1, name: 'Milk', description: '1L', price: 60, quantity: 3, unit: 'LITRES', category: { id: 1, name: 'Dairy' }, supermarket: { id: 1, name: 'Lidl' } },
    ]);
    await fixture.whenStable();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Milk');

    const list = fixture.componentInstance;
    list.toggleAll(true);
    expect(list.selectedCount()).toBe(1);
    list.searchText = 'nothing like this';
    list.applyFilters();
    expect(list.hiddenSelected()).toBe(1);
    list.toggleAll(false); // only affects what is visible
    expect(list.selectedCount()).toBe(1);
  });
});
