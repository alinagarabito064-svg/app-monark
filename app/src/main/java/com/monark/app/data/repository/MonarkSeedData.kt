package com.monark.app.data.repository

import com.monark.app.data.model.*

object MonarkSeedData {

    fun createInitialState(): MonarkAppState {
        val locations = listOf(
            StoreLocation(
                id = "SUC_CENTRAL",
                name = "Sucursal Central",
                type = LocationType.SUCURSAL,
                address = "Av. 16 de Julio #1420, Centro",
                schedule = "Lun-Sáb 09:00 - 20:30 · Dom 10:00 - 15:00",
                phone = "+591 71234001",
                latitude = -16.5000,
                longitude = -68.1335
            ),
            StoreLocation(
                id = "SUC_NORTE",
                name = "Sucursal Norte",
                type = LocationType.SUCURSAL,
                address = "Av. América #450, Zona Norte",
                schedule = "Lun-Sáb 09:30 - 20:30 · Dom 10:00 - 14:00",
                phone = "+591 71234002",
                latitude = -16.4908,
                longitude = -68.1415
            ),
            StoreLocation(
                id = "SUC_SUR",
                name = "Sucursal Sur",
                type = LocationType.SUCURSAL,
                address = "Calle 21 de Calacoto #810, Zona Sur",
                schedule = "Lun-Sáb 10:00 - 21:00 · Dom 10:30 - 16:00",
                phone = "+591 71234003",
                latitude = -16.5418,
                longitude = -68.0815
            ),
            StoreLocation(
                id = "DEP_CENTRAL",
                name = "Depósito Central",
                type = LocationType.DEPOSITO,
                address = "Parque Industrial Mz. B, Galpón 4",
                schedule = "Lun-Vie 08:00 - 18:00 · Sáb 08:30 - 13:00",
                phone = "+591 71234000",
                latitude = -16.5055,
                longitude = -68.1650
            )
        )

        val users = listOf(
            UserAccount(
                id = "USR_DUENA",
                name = "Patricia Mendoza (Dueña)",
                email = "duena@monark.bo",
                pin = "1111",
                role = Role.ADMINISTRADOR,
                subroles = listOf(Subrole.DUENA),
                assignedLocationId = null
            ),
            UserAccount(
                id = "USR_GGEN",
                name = "Carlos Rojas (Gerente General)",
                email = "operaciones@monark.bo",
                pin = "2222",
                role = Role.GERENTE,
                subroles = listOf(Subrole.GERENTE_GENERAL),
                assignedLocationId = null
            ),
            UserAccount(
                id = "USR_GSUC",
                name = "Lucía Vargas (Gerente Central)",
                email = "gerente.central@monark.bo",
                pin = "3333",
                role = Role.GERENTE,
                subroles = listOf(Subrole.GERENTE_SUCURSAL),
                assignedLocationId = "SUC_CENTRAL"
            ),
            UserAccount(
                id = "USR_CAJ",
                name = "Andrea Quispe (Cajera)",
                email = "caja.central@monark.bo",
                pin = "4444",
                role = Role.EMPLEADO,
                subroles = listOf(Subrole.CAJERO),
                assignedLocationId = "SUC_CENTRAL"
            ),
            UserAccount(
                id = "USR_VEN",
                name = "Mateo Suárez (Vendedor)",
                email = "ventas.central@monark.bo",
                pin = "5555",
                role = Role.EMPLEADO,
                subroles = listOf(Subrole.VENDEDOR),
                assignedLocationId = "SUC_CENTRAL",
                monthlyGoalBs = 15000.0
            ),
            UserAccount(
                id = "USR_ALM",
                name = "Diego Mamani (Almacenero)",
                email = "almacen@monark.bo",
                pin = "6666",
                role = Role.EMPLEADO,
                subroles = listOf(Subrole.ALMACENERO),
                assignedLocationId = "DEP_CENTRAL"
            )
        )

        val customers = listOf(
            CustomerProfile(
                id = "CLI_01",
                name = "Camila Fernández",
                email = "camila@cliente.bo",
                phone = "+591 76543210",
                birthDate = "1996-12-18", // Mes actual (diciembre) -> beneficio cumpleaños 10%
                isVip = true,
                total12MonthsBs = 4250.0,
                purchases6Months = 11,
                hasCredit = true,
                creditBalanceBs = 450.0,
                creditDueDate = "2026-12-28",
                creditOverdueDays = 0,
                pointsBalance = 320,
                pointsExpiringSoon = 45,
                digitalCardCode = "MONARK-CLI-001"
            ),
            CustomerProfile(
                id = "CLI_02",
                name = "Valeria Torrez",
                email = "valeria@cliente.bo",
                phone = "+591 76543211",
                birthDate = "1998-05-12",
                isVip = true,
                total12MonthsBs = 3400.0,
                purchases6Months = 9,
                hasCredit = true,
                creditBalanceBs = 680.0,
                creditDueDate = "2026-11-30",
                creditOverdueDays = 9,
                pointsBalance = 240,
                pointsExpiringSoon = 0,
                digitalCardCode = "MONARK-CLI-002"
            ),
            CustomerProfile(
                id = "CLI_03",
                name = "Rodrigo Arce",
                email = "rodrigo@cliente.bo",
                phone = "+591 76543212",
                birthDate = "1992-08-03",
                isVip = false,
                total12MonthsBs = 1850.0,
                purchases6Months = 6,
                hasCredit = false,
                pointsBalance = 140,
                pointsExpiringSoon = 20,
                digitalCardCode = "MONARK-CLI-003"
            ),
            CustomerProfile("CLI_04", "Mariana Soliz", "mariana@cliente.bo", "1234", "+591 76543213", "1995-12-05", false, 980.0, 3, false, 0.0, null, 0, 95, 0, "MONARK-CLI-004"),
            CustomerProfile("CLI_05", "Jorge Paz", "jorge@cliente.bo", "1234", "+591 76543214", "1990-02-21", false, 2400.0, 7, true, 220.0, "2026-12-20", 0, 180, 30, "MONARK-CLI-005"),
            CustomerProfile("CLI_06", "Elena Miranda", "elena@cliente.bo", "1234", "+591 76543215", "2000-09-14", true, 5100.0, 14, false, 0.0, null, 0, 510, 60, "MONARK-CLI-006"),
            CustomerProfile("CLI_07", "Gabriel Castro", "gabriel@cliente.bo", "1234", "+591 76543216", "1994-03-29", false, 620.0, 2, false, 0.0, null, 0, 62, 0, "MONARK-CLI-007"),
            CustomerProfile("CLI_08", "Natalia Ríos", "natalia@cliente.bo", "1234", "+591 76543217", "1997-07-11", false, 1500.0, 5, false, 0.0, null, 0, 150, 15, "MONARK-CLI-008"),
            CustomerProfile("CLI_09", "Fernando Loayza", "fernando@cliente.bo", "1234", "+591 76543218", "1989-11-22", false, 2950.0, 7, true, 900.0, "2026-12-01", 8, 295, 0, "MONARK-CLI-009"),
            CustomerProfile("CLI_10", "Daniela Flores", "daniela@cliente.bo", "1234", "+591 76543219", "2001-01-19", false, 410.0, 2, false, 0.0, null, 0, 41, 0, "MONARK-CLI-010")
        )

        val products = listOf(
            Product(1, "Blazer Sastre Monark", "Blazer entallado de lino y algodón para oficina o salida.", Department.MUJER, ProductCategory.ROPA, "Abrigos y Blazers", 380.0, 210.0, listOf("https://images.unsplash.com/photo-1591047139829-d91aecb6caea?w=600", "https://images.unsplash.com/photo-1548624313-0396c75e4b1a?w=600"), isFlashOffer = true, promoDiscountPercent = 15),
            Product(2, "Vestido Midi Floral", "Vestido fresco con caída fluida y cintura elástica.", Department.MUJER, ProductCategory.ROPA, "Vestidos", 290.0, 155.0, listOf("https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?w=600", "https://images.unsplash.com/photo-1595777457583-95e059d581b8?w=600")),
            Product(3, "Tacón Stiletto Classic", "Calzado elegante con plantilla acolchada de 7 cm.", Department.MUJER, ProductCategory.CALZADO, "Tacones", 340.0, 185.0, listOf("https://images.unsplash.com/photo-1543163521-1bf539c55dd2?w=600")),
            Product(4, "Jean Mom Fit Indigo", "Denim de tiro alto 100% algodón resistente.", Department.MUJER, ProductCategory.ROPA, "Pantalones", 240.0, 125.0, listOf("https://images.unsplash.com/photo-1541099649105-f69ad21f3246?w=600")),
            Product(5, "Camisa Oxford Slim", "Camisa manga larga de algodón peinado.", Department.HOMBRE, ProductCategory.ROPA, "Camisas", 220.0, 115.0, listOf("https://images.unsplash.com/photo-1602810318383-e386cc2a3ccf?w=600")),
            Product(6, "Chaqueta Bomber Urbana", "Chaqueta ligera impermeable con cierre metálico.", Department.HOMBRE, ProductCategory.ROPA, "Chaquetas", 410.0, 225.0, listOf("https://images.unsplash.com/photo-1551028719-00167b16eac5?w=600", "https://images.unsplash.com/photo-1591047139829-d91aecb6caea?w=600"), isFlashOffer = true, promoDiscountPercent = 20),
            Product(7, "Zapatilla Running Pace", "Zapatilla liviana con suela de goma antideslizante.", Department.HOMBRE, ProductCategory.CALZADO, "Deportivos", 450.0, 250.0, listOf("https://images.unsplash.com/photo-1542291026-7eec264c27ff?w=600", "https://images.unsplash.com/photo-1606107557195-0e29a4b5b4aa?w=600"), isFlashOffer = true, promoDiscountPercent = 10),
            Product(8, "Pantalón Chino Stretch", "Corte recto cómodo para uso diario.", Department.HOMBRE, ProductCategory.ROPA, "Pantalones", 260.0, 140.0, listOf("https://images.unsplash.com/photo-1473966968600-fa801b869a1a?w=600")),
            Product(9, "Conjunto Deportivo Kids", "Polera y jogger de algodón suave para niños.", Department.NINOS, ProductCategory.ROPA, "Conjuntos", 180.0, 95.0, listOf("https://images.unsplash.com/photo-1519238263530-99bdd11df2ea?w=600")),
            Product(10, "Zapatilla Escolar Velcro", "Calzado resistente con doble velcro y puntera reforzada.", Department.NINOS, ProductCategory.CALZADO, "Escolares", 210.0, 110.0, listOf("https://images.unsplash.com/photo-1514989940723-e8e51635b782?w=600")),
            Product(11, "Body Algodón Orgánico", "Pack de body hipoalergénico para bebé.", Department.BEBES, ProductCategory.ROPA, "Bodies", 120.0, 62.0, listOf("https://images.unsplash.com/photo-1522771930-78848d9293e8?w=600")),
            Product(12, "Zapatito Primeros Pasos", "Suela flexible antideslizante para bebés.", Department.BEBES, ProductCategory.CALZADO, "Bebés", 135.0, 70.0, listOf("https://images.unsplash.com/photo-1515488042361-ee00e0ddd4e4?w=600")),
            Product(13, "Labial Matte Velvet", "Larga duración acabado aterciopelado hidratante.", Department.BELLEZA, ProductCategory.MAQUILLAJE, "Labios", 95.0, 45.0, listOf("https://images.unsplash.com/photo-1586495777744-4413f21062fa?w=600"), isFlashOffer = true, promoDiscountPercent = 15),
            Product(14, "Base Líquida HD 24h", "Cobertura media-alta resistente al calor.", Department.BELLEZA, ProductCategory.MAQUILLAJE, "Rostro", 165.0, 82.0, listOf("https://images.unsplash.com/photo-1631214524020-7e18db9a8f92?w=600")),
            Product(15, "Paleta Sombras Nude", "12 tonos mate y satinados de alta pigmentación.", Department.BELLEZA, ProductCategory.MAQUILLAJE, "Ojos", 190.0, 92.0, listOf("https://images.unsplash.com/photo-1512496015851-a90fb38ba796?w=600")),
            Product(16, "Máscara Pestañas Volume", "Cepillo curvo con vitamina E.", Department.BELLEZA, ProductCategory.MAQUILLAJE, "Ojos", 85.0, 38.0, listOf("https://images.unsplash.com/photo-1631214540553-ff044a3ff1d4?w=600"))
        )

        // ~48 variantes con stock distribuido entre 3 sucursales y depósito
        val variants = mutableListOf<ProductVariant>()
        fun addVar(
            id: String,
            productId: Int,
            sku: String,
            barcode: String,
            size: String,
            color: String,
            c: Int,
            n: Int,
            s: Int,
            d: Int
        ) {
            variants.add(
                ProductVariant(
                    id = id,
                    productId = productId,
                    sku = sku,
                    barcode = barcode,
                    size = size,
                    color = color,
                    stockByLocation = mapOf(
                        "SUC_CENTRAL" to c,
                        "SUC_NORTE" to n,
                        "SUC_SUR" to s,
                        "DEP_CENTRAL" to d
                    )
                )
            )
        }

        addVar("V01", 1, "MNK-BLZ-S-NEG", "777000100001", "S", "Negro", 4, 6, 3, 18)
        addVar("V02", 1, "MNK-BLZ-M-NEG", "777000100002", "M", "Negro", 1, 5, 4, 15) // Crítico en Central
        addVar("V03", 1, "MNK-BLZ-M-BEI", "777000100003", "M", "Beige", 7, 3, 6, 12)
        addVar("V04", 2, "MNK-VES-S-AZU", "777000100004", "S", "Azul", 8, 4, 5, 14)
        addVar("V05", 2, "MNK-VES-M-AZU", "777000100005", "M", "Azul", 6, 6, 2, 16)
        addVar("V06", 2, "MNK-VES-L-ROS", "777000100006", "L", "Rosa", 3, 7, 4, 10)
        addVar("V07", 3, "MNK-TAC-37-NEG", "777000100007", "37", "Negro", 5, 4, 6, 12)
        addVar("V08", 3, "MNK-TAC-38-NEG", "777000100008", "38", "Negro", 1, 2, 5, 10) // Crítico en Central
        addVar("V09", 3, "MNK-TAC-39-NUD", "777000100009", "39", "Nude", 6, 5, 3, 9)
        addVar("V10", 4, "MNK-JEA-28-IND", "777000100010", "28", "Índigo", 9, 6, 7, 20)
        addVar("V11", 4, "MNK-JEA-30-IND", "777000100011", "30", "Índigo", 7, 8, 5, 22)
        addVar("V12", 4, "MNK-JEA-32-NEG", "777000100012", "32", "Negro", 4, 5, 6, 14)

        addVar("V13", 5, "MNK-CAM-M-BLA", "777000100013", "M", "Blanco", 10, 8, 7, 25)
        addVar("V14", 5, "MNK-CAM-L-BLA", "777000100014", "L", "Blanco", 6, 5, 6, 18)
        addVar("V15", 5, "MNK-CAM-M-CEL", "777000100015", "M", "Celeste", 8, 4, 5, 15)
        addVar("V16", 6, "MNK-BOM-M-VER", "777000100016", "M", "Verde Oliva", 5, 3, 6, 14)
        addVar("V17", 6, "MNK-BOM-L-NEG", "777000100017", "L", "Negro", 2, 6, 4, 16)
        addVar("V18", 6, "MNK-BOM-XL-NEG", "777000100018", "XL", "Negro", 4, 2, 3, 9)
        addVar("V19", 7, "MNK-ZAP-41-ROJ", "777000100019", "41", "Rojo", 7, 5, 8, 18)
        addVar("V20", 7, "MNK-ZAP-42-NEG", "777000100020", "42", "Negro", 1, 7, 6, 20) // Crítico en Central
        addVar("V21", 7, "MNK-ZAP-43-GRI", "777000100021", "43", "Gris", 6, 4, 5, 12)
        addVar("V22", 8, "MNK-CHI-32-KAK", "777000100022", "32", "Khaki", 8, 7, 6, 16)
        addVar("V23", 8, "MNK-CHI-34-AZU", "777000100023", "34", "Azul Marino", 6, 5, 4, 14)
        addVar("V24", 8, "MNK-CHI-36-NEG", "777000100024", "36", "Negro", 5, 6, 7, 15)

        addVar("V25", 9, "MNK-KID-6-AZU", "777000100025", "6", "Azul", 9, 6, 8, 22)
        addVar("V26", 9, "MNK-KID-8-ROJ", "777000100026", "8", "Rojo", 7, 5, 6, 18)
        addVar("V27", 9, "MNK-KID-10-GRI", "777000100027", "10", "Gris", 4, 8, 5, 16)
        addVar("V28", 10, "MNK-ESC-30-NEG", "777000100028", "30", "Negro", 8, 7, 6, 20)
        addVar("V29", 10, "MNK-ESC-32-NEG", "777000100029", "32", "Negro", 6, 4, 7, 15)
        addVar("V30", 10, "MNK-ESC-34-BLA", "777000100030", "34", "Blanco", 3, 5, 4, 12)

        addVar("V31", 11, "MNK-BEB-3M-BLA", "777000100031", "3M", "Blanco", 12, 9, 8, 30)
        addVar("V32", 11, "MNK-BEB-6M-CRE", "777000100032", "6M", "Crema", 10, 8, 7, 25)
        addVar("V33", 11, "MNK-BEB-9M-CEL", "777000100033", "9M", "Celeste", 7, 6, 9, 20)
        addVar("V34", 12, "MNK-ZBB-18-ROS", "777000100034", "18", "Rosa", 6, 5, 4, 15)
        addVar("V35", 12, "MNK-ZBB-19-AZU", "777000100035", "19", "Azul", 5, 6, 6, 14)

        addVar("V36", 13, "MNK-LAB-U-RUB", "777000100036", "3.5g", "Rubí", 14, 10, 9, 35)
        addVar("V37", 13, "MNK-LAB-U-ROS", "777000100037", "3.5g", "Rosa Palo", 11, 8, 12, 28)
        addVar("V38", 13, "MNK-LAB-U-NUD", "777000100038", "3.5g", "Nude", 4, 9, 7, 24)
        addVar("V39", 14, "MNK-BAS-30-CL1", "777000100039", "30ml", "Tono Claro", 7, 6, 5, 18)
        addVar("V40", 14, "MNK-BAS-30-MD2", "777000100040", "30ml", "Tono Medio", 9, 8, 7, 22)
        addVar("V41", 14, "MNK-BAS-30-OB3", "777000100041", "30ml", "Tono Canela", 5, 4, 6, 14)
        addVar("V42", 15, "MNK-PAL-12-NUD", "777000100042", "12 tonos", "Nude Satin", 6, 5, 8, 16)
        addVar("V43", 15, "MNK-PAL-12-SMO", "777000100043", "12 tonos", "Smokey", 3, 4, 5, 10)
        addVar("V44", 16, "MNK-MAS-10-NEG", "777000100044", "10ml", "Negro Intenso", 15, 12, 11, 30)
        addVar("V45", 16, "MNK-MAS-10-CAF", "777000100045", "10ml", "Café", 6, 5, 4, 15)

        val batches = listOf(
            BatchLot("LOT_01", "V36", "Labial Matte Velvet (Rubí)", "L-2026-01", "DEP_CENTRAL", 15, "2026-12-28", 19),
            BatchLot("LOT_02", "V39", "Base Líquida HD 24h (Tono Claro)", "L-2026-02", "SUC_CENTRAL", 7, "2027-01-04", 26),
            BatchLot("LOT_03", "V40", "Base Líquida HD 24h (Tono Medio)", "L-2026-03", "DEP_CENTRAL", 22, "2027-06-15", 188),
            BatchLot("LOT_04", "V44", "Máscara Pestañas Volume (Negro)", "L-2026-04", "DEP_CENTRAL", 30, "2027-09-20", 285),
            BatchLot("LOT_05", "V42", "Paleta Sombras Nude", "L-2026-05", "DEP_CENTRAL", 16, "2027-01-02", 24)
        )

        val promotions = listOf(
            Promotion("PROMO_1", "Temporada Belleza", "15% de descuento en labiales y blazers seleccionados", 15, Department.BELLEZA, false, "2026-12-31", isApproved = true),
            Promotion("PROMO_2", "Preventa VIP Navidad", "20% exclusivo VIP en chaquetas Bomber", 20, Department.HOMBRE, true, "2026-12-24", isApproved = true),
            Promotion("PROMO_3", "Liquidación Calzado Sur", "10% en calzado seleccionado en Sucursal Central", 10, Department.MUJER, false, "2026-12-20", isApproved = false, locationId = "SUC_CENTRAL")
        )

        val orders = listOf(
            SaleOrder(
                id = "ORD_1001",
                receiptNumber = "T-001001",
                receiptType = ReceiptType.TICKET,
                locationId = "SUC_CENTRAL",
                customerId = "CLI_01",
                customerName = "Camila Fernández",
                sellerId = "USR_VEN",
                sellerName = "Mateo Suárez (Vendedor)",
                cashierId = "USR_CAJ",
                items = listOf(
                    SaleOrderItem(1, "V01", "Blazer Sastre Monark", "S · Negro", "MNK-BLZ-S-NEG", 1, 380.0),
                    SaleOrderItem(13, "V36", "Labial Matte Velvet", "3.5g · Rubí", "MNK-LAB-U-RUB", 2, 95.0)
                ),
                subtotalBs = 570.0,
                discountBs = 0.0,
                totalBs = 570.0,
                paymentMethod = PaymentMethod.QR_BANCO_MONARK,
                qrAmountBs = 570.0,
                status = "Pagado",
                createdAt = "2026-12-08 16:40"
            ),
            SaleOrder(
                id = "ORD_1002",
                receiptNumber = "NV-001002",
                receiptType = ReceiptType.NOTA_VENTA,
                locationId = "SUC_CENTRAL",
                customerId = "CLI_01",
                customerName = "Camila Fernández",
                sellerId = null,
                cashierId = null,
                items = listOf(
                    SaleOrderItem(7, "V19", "Zapatilla Running Pace", "41 · Rojo", "MNK-ZAP-41-ROJ", 1, 450.0)
                ),
                subtotalBs = 450.0,
                totalBs = 450.0,
                paymentMethod = PaymentMethod.QR_BANCO_MONARK,
                qrAmountBs = 450.0,
                pickupLocationId = "SUC_CENTRAL",
                status = "Listo para recojo",
                isOnlineOrder = true,
                createdAt = "2026-12-09 09:15"
            ),
            SaleOrder(
                id = "ORD_1003",
                receiptNumber = "T-001003",
                receiptType = ReceiptType.TICKET,
                locationId = "SUC_CENTRAL",
                customerId = "CLI_03",
                customerName = "Rodrigo Arce",
                sellerId = "USR_VEN",
                sellerName = "Mateo Suárez (Vendedor)",
                cashierId = "USR_CAJ",
                items = listOf(
                    SaleOrderItem(6, "V17", "Chaqueta Bomber Urbana", "L · Negro", "MNK-BOM-L-NEG", 2, 410.0),
                    SaleOrderItem(7, "V20", "Zapatilla Running Pace", "42 · Negro", "MNK-ZAP-42-NEG", 2, 450.0)
                ),
                subtotalBs = 1720.0,
                totalBs = 1720.0,
                paymentMethod = PaymentMethod.COMBINADO,
                cashReceivedBs = 720.0,
                qrAmountBs = 1000.0,
                status = "Pagado",
                createdAt = "2026-12-09 10:30"
            ),
            SaleOrder(
                id = "ORD_1004",
                receiptNumber = "NV-001004",
                receiptType = ReceiptType.NOTA_VENTA,
                locationId = "SUC_CENTRAL",
                customerId = "CLI_01",
                customerName = "Camila Fernández",
                items = listOf(
                    SaleOrderItem(2, "V04", "Vestido Midi Floral", "S · Azul", "MNK-VES-S-AZU", 1, 290.0)
                ),
                subtotalBs = 290.0,
                deliveryType = DeliveryType.ENVIO_DOMICILIO,
                deliveryAddress = "Av. Arce #2631, Sopocachi (Edif. Torre Azul)",
                deliveryLat = -16.5112,
                deliveryLng = -68.1268,
                deliveryDistanceKm = 1.4,
                deliveryFeeBs = 10.0,
                totalBs = 300.0,
                paymentMethod = PaymentMethod.QR_BANCO_MONARK,
                qrAmountBs = 300.0,
                status = "Listo para envío",
                isOnlineOrder = true,
                createdAt = "2026-12-09 11:45"
            )
        )

        val reservations = listOf(
            Reservation(
                id = "RES_01",
                customerId = "CLI_01",
                customerName = "Camila Fernández",
                locationId = "SUC_CENTRAL",
                variantId = "V03",
                productName = "Blazer Sastre Monark",
                variantLabel = "M · Beige",
                totalBs = 380.0,
                depositBs = 150.0,
                remainingBs = 230.0,
                expiresAt = "2026-12-11",
                daysRemaining = 2,
                status = "Activa",
                productImageUrl = "https://images.unsplash.com/photo-1591047139829-d91aecb6caea?w=600",
                sellerId = "USR_VEN"
            ),
            Reservation(
                id = "RES_02",
                customerId = "CLI_03",
                customerName = "Rodrigo Arce",
                locationId = "SUC_CENTRAL",
                variantId = "V16",
                productName = "Chaqueta Bomber Urbana",
                variantLabel = "M · Verde Oliva",
                totalBs = 410.0,
                depositBs = 100.0,
                remainingBs = 310.0,
                expiresAt = "2026-12-14",
                daysRemaining = 5,
                status = "Activa",
                productImageUrl = "https://images.unsplash.com/photo-1551028719-00167b16eac5?w=600",
                sellerId = "USR_VEN"
            )
        )

        val pointTransactions = listOf(
            PointTransaction("PT_1", "CLI_01", 114, "Compra T-001001 (Doble puntos VIP)", "EARNED", "2026-12-08", "2027-12-08"),
            PointTransaction("PT_2", "CLI_01", 90, "Compra online NV-001002 (Doble puntos VIP)", "EARNED", "2026-12-09", "2027-12-09"),
            PointTransaction("PT_3", "CLI_01", 100, "Canje en caja Sucursal Central", "SPENT", "2026-11-20", null),
            PointTransaction("PT_4", "CLI_01", 216, "Acumulado previo temporada", "EARNED", "2026-10-12", "2027-10-12"),
            PointTransaction("PT_5", "CLI_01", 35, "Puntos vencidos (1 año RN-12)", "EXPIRED", "2026-10-01", null),
            PointTransaction("PT_6", "CLI_03", 140, "Compra T-001003", "EARNED", "2026-12-09", "2027-12-09")
        )

        val cashSessions = listOf(
            CashRegisterSession(
                id = "CAJA_01",
                cashierId = "USR_CAJ",
                cashierName = "Andrea Quispe (Cajera)",
                locationId = "SUC_CENTRAL",
                openingAmountBs = 500.0,
                cashSalesBs = 720.0,
                qrSalesBs = 1570.0,
                cashInBs = 0.0,
                cashOutBs = 50.0,
                openedAt = "2026-12-09 08:45",
                isOpen = true
            )
        )

        val cashMovements = listOf(
            CashMovement("MOV_01", "CAJA_01", "EGRESO", 50.0, "Compra bolsas de empaque emergencia", "Andrea Quispe", "2026-12-09 10:00")
        )

        val authorizations = listOf(
            AuthorizationRequest(
                id = "AUT_01",
                type = AuthorizationType.DESCUENTO_MANUAL,
                locationId = "SUC_CENTRAL",
                requestedById = "USR_VEN",
                requestedByName = "Mateo Suárez",
                description = "Descuento manual 30% por combo de 3 prendas temporada",
                discountPercent = 30,
                amountBs = 240.0,
                requiresOwner = true,
                createdAt = "2026-12-09 11:05"
            ),
            AuthorizationRequest(
                id = "AUT_02",
                type = AuthorizationType.DESCUENTO_MANUAL,
                locationId = "SUC_CENTRAL",
                requestedById = "USR_CAJ",
                requestedByName = "Andrea Quispe",
                description = "Descuento manual 15% por falla menor en etiqueta",
                discountPercent = 15,
                amountBs = 43.5,
                requiresOwner = false,
                createdAt = "2026-12-09 11:20"
            ),
            AuthorizationRequest(
                id = "AUT_03",
                type = AuthorizationType.AJUSTE_INVENTARIO,
                locationId = "DEP_CENTRAL",
                requestedById = "USR_ALM",
                requestedByName = "Diego Mamani",
                description = "Ajuste conteo físico en MNK-BLZ-M-NEG (sistema=15, contado=13)",
                amountBs = 0.0,
                referenceId = "V02",
                targetStockQty = 13,
                requiresOwner = false,
                createdAt = "2026-12-09 11:30"
            ),
            AuthorizationRequest(
                id = "AUT_04",
                type = AuthorizationType.PROMOCION,
                locationId = "SUC_CENTRAL",
                requestedById = "USR_GSUC",
                requestedByName = "Lucía Vargas",
                description = "Aprobar promoción: Liquidación Calzado Sur (10%)",
                discountPercent = 10,
                referenceId = "PROMO_3",
                requiresOwner = false,
                createdAt = "2026-12-09 11:40"
            ),
            AuthorizationRequest(
                id = "AUT_05",
                type = AuthorizationType.TRASLADO,
                locationId = "SUC_CENTRAL",
                requestedById = "USR_ALM",
                requestedByName = "Diego Mamani",
                description = "Autorizar traslado TR_003: Depósito Central → Sucursal Central (4 u.)",
                referenceId = "TR_003",
                requiresOwner = false,
                createdAt = "2026-12-09 11:50"
            )
        )

        val transfers = listOf(
            Transfer(
                id = "TR_003",
                originLocationId = "DEP_CENTRAL",
                destinationLocationId = "SUC_CENTRAL",
                status = TransferStatus.PREPARANDO,
                createdByName = "Diego Mamani",
                items = listOf(
                    TransferItem("V13", "Camisa Oxford Slim", "M · Blanco", sentQty = 4, receivedQty = 0)
                ),
                createdAt = "2026-12-09 11:50"
            ),
            Transfer(
                id = "TR_001",
                originLocationId = "DEP_CENTRAL",
                destinationLocationId = "SUC_CENTRAL",
                status = TransferStatus.EN_TRANSITO,
                createdByName = "Diego Mamani",
                items = listOf(
                    TransferItem("V02", "Blazer Sastre Monark", "M · Negro", sentQty = 5, receivedQty = 0),
                    TransferItem("V08", "Tacón Stiletto Classic", "38 · Negro", sentQty = 4, receivedQty = 0)
                ),
                createdAt = "2026-12-09 09:00"
            ),
            Transfer(
                id = "TR_002",
                originLocationId = "DEP_CENTRAL",
                destinationLocationId = "SUC_NORTE",
                status = TransferStatus.RECIBIDO,
                createdByName = "Diego Mamani",
                items = listOf(
                    TransferItem("V20", "Zapatilla Running Pace", "42 · Negro", sentQty = 6, receivedQty = 6)
                ),
                createdAt = "2026-12-08 14:20",
                receivedAt = "2026-12-08 17:10"
            )
        )

        val defectives = listOf(
            DefectiveRecord(
                id = "DEF_001",
                variantId = "V06",
                productName = "Vestido Midi Floral",
                variantLabel = "L · Rosa",
                locationId = "SUC_CENTRAL",
                quantity = 1,
                reason = "Costura descocida en cierre lateral",
                status = "Separado para revisión",
                reportedByName = "Diego Mamani",
                createdAt = "2026-12-09 09:30"
            )
        )

        val notifications = listOf(
            AppNotification("NOT_1", "Stock crítico en Sucursal Central", "3 variantes tienen solo 1 unidad disponible (Blazer M Negro, Tacón 38 Negro, Zapatilla 42 Negro).", "STOCK", "SUC_CENTRAL", listOf(Subrole.DUENA, Subrole.GERENTE_GENERAL, Subrole.GERENTE_SUCURSAL, Subrole.ALMACENERO), createdAt = "2026-12-09 09:10"),
            AppNotification("NOT_2", "Lotes próximos a vencer (<= 30 días)", "Hay 3 lotes de maquillaje con vencimiento menor a 30 días (Labial Rubí, Base Claro, Paleta Nude).", "LOTE", null, listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL, Subrole.ALMACENERO), createdAt = "2026-12-09 08:30"),
            AppNotification("NOT_3", "Venta alta registrada (>= 1.500 Bs)", "Venta T-001003 por 1.720,00 Bs en Sucursal Central.", "VENTA_ALTA", "SUC_CENTRAL", listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL), createdAt = "2026-12-09 10:31"),
            AppNotification("NOT_4", "Cliente con atraso en crédito", "Valeria Torrez (9 días de atraso) y Fernando Loayza (8 días de atraso).", "CREDITO", "SUC_CENTRAL", listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL), createdAt = "2026-12-09 08:00"),
            AppNotification("NOT_9", "Compra de cliente VIP", "Camila Fernández (VIP) realizó compra online NV-001002 por 450,00 Bs.", "VIP", "SUC_CENTRAL", listOf(Subrole.DUENA, Subrole.GERENTE_SUCURSAL), createdAt = "2026-12-09 09:16"),
            AppNotification("NOT_10", "Proveedor confirmó orden OC-2026-08", "Textiles Andinos S.R.L. confirmó despacho hacia Depósito Central.", "PROVEEDOR", "DEP_CENTRAL", listOf(Subrole.DUENA), createdAt = "2026-12-09 08:15"),
            AppNotification("NOT_11", "Pago a proveedor próximo a vencer", "Factura OC-2026-05 por 4.200,00 Bs vence en 3 días.", "PROVEEDOR", "DEP_CENTRAL", listOf(Subrole.DUENA), createdAt = "2026-12-09 08:10"),
            AppNotification("NOT_5", "Meta mensual cercana", "Mateo Suárez alcanzó el 82% de su meta mensual (15.000 Bs).", "META", "SUC_CENTRAL", listOf(Subrole.VENDEDOR), createdAt = "2026-12-09 10:40"),
            AppNotification("NOT_6", "Reserva por vencer en 2 días", "Tu reserva RES_01 (Blazer Sastre Monark M · Beige) vence el 11/12/2026.", "RESERVA", "SUC_CENTRAL", targetCustomerId = "CLI_01", createdAt = "2026-12-09 09:00"),
            AppNotification("NOT_7", "¡Beneficio de cumpleaños activo!", "Tienes 10% de descuento disponible en una compra durante todo diciembre.", "CUMPLEANOS", null, targetCustomerId = "CLI_01", createdAt = "2026-12-01 08:00"),
            AppNotification("NOT_8", "Puntos próximos a vencer", "Tienes 45 puntos próximos a vencer este mes. Úsalos en caja.", "PUNTOS", null, targetCustomerId = "CLI_01", createdAt = "2026-12-05 10:00")
        )

        val auditLogs = listOf(
            AuditLogEntry("AUD_1", "Andrea Quispe (Cajera)", "Cajero", "APERTURA_CAJA", "Apertura con 500.00 Bs", "SUC_CENTRAL", createdAt = "2026-12-09 08:45"),
            AuditLogEntry("AUD_2", "Diego Mamani (Almacenero)", "Almacenero", "TRASLADO_ENVIADO", "Traslado TR_001 enviado a Sucursal Central", "DEP_CENTRAL", createdAt = "2026-12-09 09:00")
        )

        return MonarkAppState(
            locations = locations,
            users = users,
            customers = customers,
            products = products,
            variants = variants,
            batches = batches,
            promotions = promotions,
            orders = orders,
            reservations = reservations,
            pointTransactions = pointTransactions,
            cashSessions = cashSessions,
            cashMovements = cashMovements,
            authorizations = authorizations,
            transfers = transfers,
            goodsReceipts = emptyList(),
            defectives = defectives,
            physicalCounts = emptyList(),
            notifications = notifications,
            offlineQueue = emptyList(),
            auditLogs = auditLogs,
            stockWatchlist = emptyList(),
            receiptCounter = 1004
        )
    }
}
