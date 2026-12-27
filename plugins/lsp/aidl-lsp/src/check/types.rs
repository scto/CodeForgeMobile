//! Classification of parameter types for the Binder marshalling rules (reference §2/§3).

use super::Scope;
use crate::ast::{DeclKind, TypeRef};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum TypeClass {
    Void,
    /// `boolean byte char int long float double`
    Primitive,
    /// `String`, `CharSequence`
    StringLike,
    /// `IBinder` or any AIDL interface
    Binder,
    /// `@Backing` enum – behaves like a primitive
    Enum,
    /// `FileDescriptor`, `ParcelFileDescriptor`
    FileDescriptor,
    /// `T[]`, `T[N]`
    Array,
    /// `List<…>`, `Map<…>`
    Container,
    /// structured parcelable or `ParcelableHolder`
    Parcelable,
    /// `parcelable X;`
    UnstructuredParcelable,
    Union,
    /// Not resolvable (missing import, unknown workspace) – rules stay silent.
    Unknown,
}

impl TypeClass {
    /// Types that need an explicit `in`/`out`/`inout` tag as method parameter.
    pub fn requires_direction(self) -> bool {
        matches!(
            self,
            Self::FileDescriptor
                | Self::Array
                | Self::Container
                | Self::Parcelable
                | Self::UnstructuredParcelable
                | Self::Union
        )
    }

    /// Types for which only `in` is allowed.
    pub fn in_only(self) -> bool {
        matches!(self, Self::Primitive | Self::StringLike | Self::Binder | Self::Enum)
    }

    pub fn describe(self) -> &'static str {
        match self {
            Self::Void => "void",
            Self::Primitive => "primitiver Typ",
            Self::StringLike => "String-Typ",
            Self::Binder => "Interface/IBinder",
            Self::Enum => "Enum",
            Self::FileDescriptor => "Dateideskriptor",
            Self::Array => "Array",
            Self::Container => "Container",
            Self::Parcelable => "Parcelable",
            Self::UnstructuredParcelable => "Parcelable",
            Self::Union => "Union",
            Self::Unknown => "unbekannter Typ",
        }
    }
}

pub const PRIMITIVES: &[&str] = &["boolean", "byte", "char", "int", "long", "float", "double"];

pub fn classify(ty: &TypeRef, scope: &Scope<'_>) -> TypeClass {
    if ty.is_array() {
        return TypeClass::Array;
    }
    let name = ty.base_name();
    match name.as_str() {
        "" => TypeClass::Unknown,
        "void" => TypeClass::Void,
        n if PRIMITIVES.contains(&n) => TypeClass::Primitive,
        "String" | "CharSequence" | "java.lang.String" | "java.lang.CharSequence" => TypeClass::StringLike,
        "IBinder" | "android.os.IBinder" => TypeClass::Binder,
        "FileDescriptor" | "ParcelFileDescriptor" | "android.os.ParcelFileDescriptor" | "java.io.FileDescriptor" => {
            TypeClass::FileDescriptor
        }
        "List" | "Map" | "java.util.List" | "java.util.Map" => TypeClass::Container,
        "ParcelableHolder" | "android.os.ParcelableHolder" => TypeClass::Parcelable,
        n => match scope.resolve(n) {
            Some(DeclKind::Interface) => TypeClass::Binder,
            Some(DeclKind::StructuredParcelable) => TypeClass::Parcelable,
            Some(DeclKind::UnstructuredParcelable) => TypeClass::UnstructuredParcelable,
            Some(DeclKind::Union) => TypeClass::Union,
            Some(DeclKind::Enum) => TypeClass::Enum,
            None => TypeClass::Unknown,
        },
    }
}
