-- ============================================================================
-- Tenant / POS V11: Parametrización por defecto de Categorías principales y
-- Subcategorías estándar para supermercados y minimercados en Colombia.
--
-- Idempotencia segura en MySQL 8:
--   * Para categorías raíz (id_categoria_padre IS NULL), se valida NOT EXISTS
--     porque en MySQL los valores NULL no colisionan en índices UNIQUE.
--   * Para subcategorías, se resuelve dinámicamente el id_categoria del padre
--     por descripción y se aplica INSERT IGNORE respetando
--     uk_categoria_padre_descripcion.
-- ============================================================================

-- 1. Categorías principales (14)
INSERT INTO `categoria` (`id_categoria_padre`, `descripcion`, `activo`)
SELECT NULL, r.descripcion, 1
FROM (
  SELECT 'Lácteos y Huevos' AS descripcion
  UNION ALL SELECT 'Despensa y Abarrotes'
  UNION ALL SELECT 'Bebidas'
  UNION ALL SELECT 'Café, Chocolate y Desayuno'
  UNION ALL SELECT 'Panadería y Repostería'
  UNION ALL SELECT 'Snacks y Confitería'
  UNION ALL SELECT 'Carnes, Pollo y Pescados'
  UNION ALL SELECT 'Frutas y Verduras (Fruver)'
  UNION ALL SELECT 'Congelados y Refrigerados'
  UNION ALL SELECT 'Aseo del Hogar'
  UNION ALL SELECT 'Cuidado Personal'
  UNION ALL SELECT 'Bebés'
  UNION ALL SELECT 'Mascotas'
  UNION ALL SELECT 'Hogar y Miscelánea'
) r
WHERE NOT EXISTS (
  SELECT 1
  FROM `categoria` c
  WHERE c.id_categoria_padre IS NULL
    AND c.descripcion = r.descripcion
);

-- 2. Subcategorías por categoría principal (70)
INSERT IGNORE INTO `categoria` (`id_categoria_padre`, `descripcion`, `activo`)
SELECT p.id_categoria, s.subcategoria, 1
FROM (
  -- Lácteos y Huevos
  SELECT 'Lácteos y Huevos' AS padre, 'Leche entera' AS subcategoria
  UNION ALL SELECT 'Lácteos y Huevos', 'Leche deslactosada'
  UNION ALL SELECT 'Lácteos y Huevos', 'Leche descremada y vegetal'
  UNION ALL SELECT 'Lácteos y Huevos', 'Quesos'
  UNION ALL SELECT 'Lácteos y Huevos', 'Yogures y kumis'
  UNION ALL SELECT 'Lácteos y Huevos', 'Mantequilla y margarina'
  UNION ALL SELECT 'Lácteos y Huevos', 'Huevos'

  -- Despensa y Abarrotes
  UNION ALL SELECT 'Despensa y Abarrotes', 'Arroz y granos'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Aceites y grasas'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Pastas alimenticias'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Harinas y arepas'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Azúcar y endulzantes'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Sal y condimentos'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Salsas y aderezos'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Enlatados y conservas'
  UNION ALL SELECT 'Despensa y Abarrotes', 'Sopas y cremas'

  -- Bebidas
  UNION ALL SELECT 'Bebidas', 'Gaseosas'
  UNION ALL SELECT 'Bebidas', 'Aguas'
  UNION ALL SELECT 'Bebidas', 'Jugos y néctares'
  UNION ALL SELECT 'Bebidas', 'Bebidas hidratantes y energizantes'
  UNION ALL SELECT 'Bebidas', 'Té líquido y aromáticas'
  UNION ALL SELECT 'Bebidas', 'Cervezas'
  UNION ALL SELECT 'Bebidas', 'Licores y vinos'

  -- Café, Chocolate y Desayuno
  UNION ALL SELECT 'Café, Chocolate y Desayuno', 'Café molido y soluble'
  UNION ALL SELECT 'Café, Chocolate y Desayuno', 'Chocolate de mesa'
  UNION ALL SELECT 'Café, Chocolate y Desayuno', 'Cereales y avena'
  UNION ALL SELECT 'Café, Chocolate y Desayuno', 'Mermeladas y miel'
  UNION ALL SELECT 'Café, Chocolate y Desayuno', 'Modificadores de leche'

  -- Panadería y Repostería
  UNION ALL SELECT 'Panadería y Repostería', 'Pan tajado y de molde'
  UNION ALL SELECT 'Panadería y Repostería', 'Panadería fresca'
  UNION ALL SELECT 'Panadería y Repostería', 'Tortas y ponqués'
  UNION ALL SELECT 'Panadería y Repostería', 'Galletas y tostadas'

  -- Snacks y Confitería
  UNION ALL SELECT 'Snacks y Confitería', 'Papas y pasabocas'
  UNION ALL SELECT 'Snacks y Confitería', 'Dulces y caramelos'
  UNION ALL SELECT 'Snacks y Confitería', 'Chocolatinas'
  UNION ALL SELECT 'Snacks y Confitería', 'Frutos secos y maní'

  -- Carnes, Pollo y Pescados
  UNION ALL SELECT 'Carnes, Pollo y Pescados', 'Carne de res'
  UNION ALL SELECT 'Carnes, Pollo y Pescados', 'Carne de cerdo'
  UNION ALL SELECT 'Carnes, Pollo y Pescados', 'Pollo y aves'
  UNION ALL SELECT 'Carnes, Pollo y Pescados', 'Pescados y mariscos'
  UNION ALL SELECT 'Carnes, Pollo y Pescados', 'Carnes frías y embutidos'

  -- Frutas y Verduras (Fruver)
  UNION ALL SELECT 'Frutas y Verduras (Fruver)', 'Frutas frescas'
  UNION ALL SELECT 'Frutas y Verduras (Fruver)', 'Verduras y hortalizas'
  UNION ALL SELECT 'Frutas y Verduras (Fruver)', 'Tubérculos y raíces'
  UNION ALL SELECT 'Frutas y Verduras (Fruver)', 'Hierbas y aromáticas'

  -- Congelados y Refrigerados
  UNION ALL SELECT 'Congelados y Refrigerados', 'Helados y postres'
  UNION ALL SELECT 'Congelados y Refrigerados', 'Comidas congeladas'
  UNION ALL SELECT 'Congelados y Refrigerados', 'Verduras y frutas congeladas'
  UNION ALL SELECT 'Congelados y Refrigerados', 'Masas y arepas refrigeradas'

  -- Aseo del Hogar
  UNION ALL SELECT 'Aseo del Hogar', 'Detergentes y suavizantes'
  UNION ALL SELECT 'Aseo del Hogar', 'Blanqueadores y desinfectantes'
  UNION ALL SELECT 'Aseo del Hogar', 'Lavaloza'
  UNION ALL SELECT 'Aseo del Hogar', 'Papel higiénico y servilletas'
  UNION ALL SELECT 'Aseo del Hogar', 'Limpiadores de pisos y superficies'
  UNION ALL SELECT 'Aseo del Hogar', 'Bolsas y utensilios de aseo'

  -- Cuidado Personal
  UNION ALL SELECT 'Cuidado Personal', 'Cuidado oral'
  UNION ALL SELECT 'Cuidado Personal', 'Jabones y geles de baño'
  UNION ALL SELECT 'Cuidado Personal', 'Shampoo y cuidado capilar'
  UNION ALL SELECT 'Cuidado Personal', 'Desodorantes'
  UNION ALL SELECT 'Cuidado Personal', 'Protección femenina'
  UNION ALL SELECT 'Cuidado Personal', 'Cuidado de la piel y afeitado'

  -- Bebés
  UNION ALL SELECT 'Bebés', 'Pañales'
  UNION ALL SELECT 'Bebés', 'Pañitos húmedos y cuidado'
  UNION ALL SELECT 'Bebés', 'Fórmulas y compotas'

  -- Mascotas
  UNION ALL SELECT 'Mascotas', 'Alimento para perros'
  UNION ALL SELECT 'Mascotas', 'Alimento para gatos'
  UNION ALL SELECT 'Mascotas', 'Arena y accesorios'

  -- Hogar y Miscelánea
  UNION ALL SELECT 'Hogar y Miscelánea', 'Desechables'
  UNION ALL SELECT 'Hogar y Miscelánea', 'Pilas y bombillos'
  UNION ALL SELECT 'Hogar y Miscelánea', 'Papelería y miscelánea'
) s
JOIN `categoria` p
  ON p.id_categoria_padre IS NULL
 AND p.descripcion = s.padre;
