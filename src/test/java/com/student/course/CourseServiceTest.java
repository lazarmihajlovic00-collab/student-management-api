package com.student.course;

import com.student.department.Department;
import com.student.department.DepartmentRepository;
import com.student.exception.CourseAlreadyExistsException;
import com.student.exception.CourseNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @InjectMocks
    private CourseService courseService;

    @Test
    void shouldCreateCourse() {
        CourseRequest request = new CourseRequest();
        request.setName("Object Oriented Programming");
        request.setCode("OOP");
        request.setCredits(6);
        request.setMaxStudents(50);
        request.setDepartmentId(1);

        Department department = new Department(1, "SE", "Software Engineering");

        when(courseRepository.existsByCode("OOP")).thenReturn(false);
        when(departmentRepository.findById(1)).thenReturn(Optional.of(department));

        courseService.createCourse(request);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(captor.capture());

        Course savedCourse = captor.getValue();
        assertEquals("Object Oriented Programming", savedCourse.getName());
        assertEquals("OOP", savedCourse.getCode());
        assertEquals(6, savedCourse.getCredits());
        assertEquals(50, savedCourse.getMaxStudents());
        assertEquals(department, savedCourse.getDepartment());
    }

    @Test
    void shouldThrowWhenCourseCodeAlreadyExists() {

        CourseRequest request = new CourseRequest();
        request.setName("Object Oriented Programming");
        request.setCode("OOP");

        when(courseRepository.existsByCode("OOP")).thenReturn(true);


        assertThrows(
                CourseAlreadyExistsException.class,
                () -> courseService.createCourse(request)
        );
    }

    @Test
    void shouldReturnCourseById() {

        Course course = new Course();
        course.setId(1);
        course.setCode("OOP");
        course.setName("Object Oriented Programming");
        course.setCredits(6);
        course.setMaxStudents(50);

        when(courseRepository.findById(1)).thenReturn(Optional.of(course));


        CourseResponse result = courseService.getCourseResponseById(1);


        assertNotNull(result);
        assertEquals("OOP", result.getCode());
        assertEquals("Object Oriented Programming", result.getName());
        assertEquals(6, result.getCredits());
    }

    @Test
    void shouldThrowWhenCourseNotFound() {

        when(courseRepository.findById(1)).thenReturn(Optional.empty());


        assertThrows(
                CourseNotFoundException.class,
                () -> courseService.getCourseResponseById(1)
        );
    }
}