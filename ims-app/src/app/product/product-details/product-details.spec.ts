import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, provideRouter } from '@angular/router';
import { ProductDetails } from './product-details';

describe('ProductDetails', () => {
  it('loads the product from the route id', async () => {
    await TestBed.configureTestingModule({
      imports: [ProductDetails],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '7' } } } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(ProductDetails);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController)
      .expectOne('http://localhost:8080/api/products/7')
      .flush({ id: 7, name: 'Tea', description: '', price: 5, quantity: 20, unit: 'UNITS', category: { id: 1, name: 'Drinks' }, supermarket: { id: 1, name: 'Lidl' } });
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Tea');
  });
});
