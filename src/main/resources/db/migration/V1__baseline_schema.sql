-- V1: Esquema base idempotente (compatible con bases nuevas y existentes via baseline-on-migrate)

CREATE TABLE IF NOT EXISTS usuarios (
    id UUID PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    rol VARCHAR(255) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS productos (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    categoria VARCHAR(255),
    brand VARCHAR(255),
    price NUMERIC(10, 2) NOT NULL,
    cost NUMERIC(10, 2),
    stock INTEGER,
    min_stock INTEGER,
    sizes TEXT[],
    colors TEXT[],
    image VARCHAR(255),
    barcode VARCHAR(255),
    status VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS variantes (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL,
    size VARCHAR(255) NOT NULL,
    color VARCHAR(255),
    stock INTEGER,
    barcode VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS clientes (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    phone VARCHAR(255),
    email VARCHAR(255),
    address VARCHAR(255),
    total_purchases NUMERIC(12, 2),
    last_purchase_date TIMESTAMP,
    tier VARCHAR(255) NOT NULL DEFAULT 'nuevo',
    preferences TEXT[],
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ventas (
    id UUID PRIMARY KEY,
    sale_number VARCHAR(255) UNIQUE,
    user_id UUID,
    vendedor_id UUID,
    customer_id UUID,
    subtotal NUMERIC(10, 2) NOT NULL,
    discount NUMERIC(10, 2),
    tax NUMERIC(10, 2),
    total NUMERIC(10, 2) NOT NULL,
    payment_method VARCHAR(255),
    status VARCHAR(255),
    notes VARCHAR(255),
    created_by VARCHAR(255),
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS venta_items (
    id UUID PRIMARY KEY,
    sale_id UUID NOT NULL REFERENCES ventas(id) ON DELETE CASCADE,
    product_id UUID,
    product_name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL,
    size VARCHAR(255),
    color VARCHAR(255),
    unit_price NUMERIC(10, 2) NOT NULL,
    subtotal NUMERIC(10, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS movimientos_inventario (
    id UUID PRIMARY KEY,
    movement_number VARCHAR(255) UNIQUE,
    type VARCHAR(255) NOT NULL,
    product_id UUID NOT NULL,
    variante_id UUID,
    product_name VARCHAR(255),
    quantity INTEGER NOT NULL,
    quantity_before INTEGER,
    quantity_after INTEGER,
    reason VARCHAR(255) NOT NULL,
    supplier VARCHAR(255),
    invoice VARCHAR(255),
    unit_cost NUMERIC(12, 2),
    total_cost NUMERIC(12, 2),
    created_by VARCHAR(255),
    notes VARCHAR(255),
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS gastos (
    id UUID PRIMARY KEY,
    description VARCHAR(255) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    category VARCHAR(255),
    receipt VARCHAR(255),
    user_id UUID,
    created_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS achievements (
    id UUID PRIMARY KEY,
    achievement_key VARCHAR(255) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    icon VARCHAR(255),
    category VARCHAR(255),
    tier VARCHAR(255),
    requirement INTEGER,
    points INTEGER
);

CREATE TABLE IF NOT EXISTS user_achievements (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    achievement_id UUID NOT NULL REFERENCES achievements(id),
    progress INTEGER,
    unlocked BOOLEAN NOT NULL DEFAULT FALSE,
    unlocked_at TIMESTAMP,
    CONSTRAINT uk_user_achievement UNIQUE (user_id, achievement_id)
);

CREATE TABLE IF NOT EXISTS user_stats (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE,
    total_points INTEGER,
    level INTEGER,
    current_streak INTEGER,
    longest_streak INTEGER,
    total_sales_completed INTEGER,
    total_revenue_generated NUMERIC(12, 2),
    joined_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS goals (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    type VARCHAR(255),
    metric VARCHAR(255),
    target INTEGER NOT NULL,
    current INTEGER,
    start_date TIMESTAMP,
    end_date TIMESTAMP,
    status VARCHAR(255),
    reward VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS configuracion (
    id UUID PRIMARY KEY,
    business_name VARCHAR(255),
    ruc VARCHAR(255),
    address VARCHAR(255),
    phone VARCHAR(255),
    currency VARCHAR(255),
    tax_percent DOUBLE PRECISION,
    ticket_footer_message VARCHAR(500),
    logo_url VARCHAR(1000),
    ticket_printer VARCHAR(255),
    auto_print BOOLEAN,
    email_notifications BOOLEAN,
    low_stock_alerts BOOLEAN,
    low_stock_threshold INTEGER,
    allow_negative_stock BOOLEAN,
    exchange_rateusd DOUBLE PRECISION,
    exchange_rateeur DOUBLE PRECISION,
    yape_qr_url VARCHAR(1000),
    plin_qr_url VARCHAR(1000),
    yape_phone VARCHAR(255),
    plin_phone VARCHAR(255),
    module_sizes BOOLEAN,
    module_colors BOOLEAN,
    module_brand BOOLEAN,
    module_expiration BOOLEAN,
    module_serial BOOLEAN,
    module_warranty BOOLEAN
);
