import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CartService } from './cart';

@Injectable({
  providedIn: 'root'
})
export class OrderService {

  private apiUrl = '/api/pedidos';

  constructor(
    private http: HttpClient,
    private cartService: CartService
  ) { }

  createOrder(direccion: string, ciudad: string): Observable<any> {
    const itemsSimples = this.cartService.getItems().map(item => ({
      productoId: item.producto.id,
      cantidad: item.cantidad
    }));

    const body = {
      direccionEnvio: direccion,
      ciudad: ciudad,
      total: this.cartService.getTotal(),
      items: itemsSimples
    };

    return this.http.post(`${this.apiUrl}/checkout`, body);
  }

  getAllOrders(): Observable<any[]> {
    return this.http.get<any[]>(this.apiUrl);
  }

  updateOrderStatus(pedidoId: number, nuevoEstado: string): Observable<any> {
    return this.http.put(`${this.apiUrl}/${pedidoId}/estado`, {}, {
      params: { estado: nuevoEstado }
    });
  }

  getMyOrders(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/mis-pedidos`);
  }
}
