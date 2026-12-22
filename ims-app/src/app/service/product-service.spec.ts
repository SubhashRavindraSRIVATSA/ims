import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ProductService } from './product-service';

describe('ProductService', () => {
  let service: ProductService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ProductService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads products from the API', () => {
    service.getProductsList().subscribe((p) => expect(p.length).toBe(0));
    http.expectOne('http://localhost:8080/api/products').flush([]);
  });

  it('sends the category id when creating a product', () => {
    const payload = { name: 'Rice', description: '', price: 10, quantity: 5, unit: 'KILOGRAMS' as const, icon: null, category: { id: 1 }, supermarket: { id: 1 } };
    service.createProduct(payload).subscribe();
    const req = http.expectOne('http://localhost:8080/api/products');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.category.id).toBe(1);
    req.flush({});
  });
});
