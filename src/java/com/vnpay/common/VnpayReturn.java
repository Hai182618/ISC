/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/JSP_Servlet/Servlet.java to edit this template
 */
package com.vnpay.common;

import dao.OrderDAO;
import dao.OrderDetailDAO;
import dao.PaymentDAO;
import dto.OrderDTO;
import dto.OrderDetailDTO;
import dto.PaymentDTO;
import dto.CartDTO;
import dto.CartItemDTO;
import dto.ProductDTO;
import javax.servlet.ServletException;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class VnpayReturn extends HttpServlet {

    private final OrderDAO orderDao = new OrderDAO();
    private final OrderDetailDAO detailDao = new OrderDetailDAO();
    private final PaymentDAO paymentDao = new PaymentDAO();

    protected void processRequest(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        System.out.println("==== VNPay Return ====");
        Enumeration<String> params = request.getParameterNames();
        while (params.hasMoreElements()) {
            String param = params.nextElement();
            System.out.println(param + "=" + request.getParameter(param));
        }

        try {
            Map<String, String> fields = new HashMap<>();
            for (Enumeration<String> params2 = request.getParameterNames(); params2.hasMoreElements();) {
                String fieldName = params2.nextElement();
                String fieldValue = request.getParameter(fieldName);
                if (fieldValue != null && !fieldValue.isEmpty()) {
                    fields.put(fieldName, fieldValue);
                }
            }

            String vnp_SecureHash = request.getParameter("vnp_SecureHash");
            fields.remove("vnp_SecureHashType");
            fields.remove("vnp_SecureHash");

            String signValue = Config.hashAllFields(fields);
            if (!signValue.equals(vnp_SecureHash)) {
                request.setAttribute("paymentResult", "invalid");
                request.setAttribute("retryLink", request.getContextPath() + "/user/checkout.jsp?retry=true");
                String path = request.getContextPath() + "/user/paymentResult.jsp";
                request.getRequestDispatcher("/user/paymentResult.jsp").forward(request, response);
                return;
            }

            String responseCode = request.getParameter("vnp_ResponseCode");
            String fullTxnRef = request.getParameter("vnp_TxnRef");
            String transactionNo = request.getParameter("vnp_TransactionNo");
            long amount = Long.parseLong(request.getParameter("vnp_Amount")) / 100;
            String cardType = request.getParameter("vnp_CardType");

            int orderId;
            try {
                String[] parts = fullTxnRef.split("-");
                orderId = Integer.parseInt(parts[0]);
                System.out.println("Parsed orderId from vnp_TxnRef: " + orderId);
            } catch (Exception ex) {
                request.setAttribute("paymentResult", "error");
                request.setAttribute("retryLink", request.getContextPath() + "/user/checkout.jsp?retry=true");
                String path = request.getContextPath() + "/user/paymentResult.jsp";
                request.getRequestDispatcher("/user/paymentResult.jsp").forward(request, response);
                return;
            }

            HttpSession session = request.getSession();
            Object sessionObj = session.getAttribute("PENDING_ORDER");
            if (!(sessionObj instanceof Map)) {
                request.setAttribute("paymentResult", "error");
                request.setAttribute("retryLink", request.getContextPath() + "/user/checkout.jsp?retry=true");
                String path = request.getContextPath() + "/user/paymentResult.jsp";
                request.getRequestDispatcher("/user/paymentResult.jsp").forward(request, response);
                return;
            }

            Map<String, Object> orderSessionData = (Map<String, Object>) sessionObj;

            PaymentDTO paymentDTO = new PaymentDTO();
            paymentDTO.setOrderID(orderId);
            paymentDTO.setPaymentMethod(cardType);
            paymentDTO.setPaymentStatus("00".equals(responseCode) ? "Paid" : "Unpaid");
            paymentDTO.setPaymentDate(new java.sql.Date(System.currentTimeMillis()));
            paymentDTO.setTransactionCode(transactionNo);
            paymentDao.addPayment(paymentDTO);

            String checkoutType = (String) orderSessionData.get("checkoutType");

            if ("00".equals(responseCode)) {
                OrderDTO order = new OrderDTO();
                order.setStatus("Processing");
                order.setOrderID(orderId);
                order.setNote("");
                boolean updated = orderDao.updateOrderAfterPayment(order);

                if (updated) {
                    if ("BUY_NOW".equals(checkoutType)) {
                        int productId = Integer.parseInt(String.valueOf(orderSessionData.get("productId")));
                        int quantity = Integer.parseInt(String.valueOf(orderSessionData.get("quantity")));
                        String size = (String) orderSessionData.get("size");
                        String color = (String) orderSessionData.get("color");
                        int attributeId;
                        if ((size == null || size.isEmpty()) && (color == null || color.isEmpty())) {
                            attributeId = detailDao.getAttributeIdByProduct(productId);
                        } else if (size == null || size.isEmpty()) {
                            attributeId = detailDao.getAttributeIdByProductColor(productId, color);
                        } else if (color == null || color.isEmpty()) {
                            attributeId = detailDao.getAttributeIdByProductSize(productId, size);
                        } else {
                            attributeId = detailDao.getAttributeIdByProductSizeColor(productId, color, size);
                        }
                        double unitPrice = detailDao.getUnitPriceByAttributeId(attributeId);
                        OrderDetailDTO detail = new OrderDetailDTO(orderId, attributeId, quantity, unitPrice);
                        detailDao.addOrderDetail(detail);
                        detailDao.updateProductVariantQuantity(attributeId, quantity);
                    } else if ("CART".equals(checkoutType)) {
                        Object cartObj = session.getAttribute("CART");
                        if (cartObj instanceof CartDTO) {
                            CartDTO cart = (CartDTO) cartObj;
                            for (CartItemDTO item : cart.getCartItems()) {
                                ProductDTO product = item.getProduct();
                                int attributeId = detailDao.getAttributeIdByProductSizeColor(
                                        product.getProductID(), product.getColor(), product.getSize());
                                double unitPrice = detailDao.getUnitPriceByAttributeId(attributeId);
                                OrderDetailDTO detail = new OrderDetailDTO(orderId, attributeId, item.getQuantity(), unitPrice);
                                detailDao.addOrderDetail(detail);
                                detailDao.updateProductVariantQuantity(attributeId, item.getQuantity());
                            }
                            session.removeAttribute("CART");
                        }
                    }

                    session.removeAttribute("PENDING_ORDER");
                    session.removeAttribute("TEMP_ORDER_ID");

                    request.setAttribute("paymentResult", "success");
                    request.setAttribute("transactionId", transactionNo);
                    request.setAttribute("amount", String.format("%,.0f", (double) amount));
                    request.setAttribute("orderInfo", request.getParameter("vnp_OrderInfo"));
                } else {
                    request.setAttribute("paymentResult", "error");
                    String retryLink = "BUY_NOW".equals(checkoutType) ? request.getContextPath() + "/user/checkout.jsp?retry=true" : "/user/shipping.jsp?retry=true";
                    request.setAttribute("retryLink", retryLink);
                }
            } else {
                OrderDTO order = new OrderDTO();
                order.setOrderID(orderId);
                order.setStatus("Failed");
                order.setNote("Order payment failed");
                boolean updated = orderDao.updateOrderStatusAndNote(order);
                request.setAttribute("paymentResult", "failed");
                String retryLink = "BUY_NOW".equals(checkoutType) ? request.getContextPath() + "/user/checkout.jsp?retry=true" : "/user/shipping.jsp?retry=true";
                request.setAttribute("retryLink", retryLink);
            }
        } catch (Exception e) {
            Logger.getLogger(VnpayReturn.class.getName()).log(Level.SEVERE, null, e);
            request.setAttribute("paymentResult", "error");
            request.setAttribute("retryLink", request.getContextPath() + "/user/checkout.jsp?retry=true");
        }
        String path = request.getContextPath() + "/user/paymentResult.jsp";
        request.getRequestDispatcher("/user/paymentResult.jsp").forward(request, response);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processRequest(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        processRequest(request, response);
    }

    @Override
    public String getServletInfo() {
        return "Handles VNPay return and creates order";
    }
}
