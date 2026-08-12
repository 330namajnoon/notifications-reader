# La app de uso propio se distribuye sin minificar (isMinifyEnabled = false), así que este
# fichero está prácticamente vacío. Si algún día se activa R8, lo primero que hay que
# conservar son los modelos serializables y las entidades de Room, cuyos nombres se usan por
# reflexión en tiempo de ejecución.
-keepattributes *Annotation*, InnerClasses
